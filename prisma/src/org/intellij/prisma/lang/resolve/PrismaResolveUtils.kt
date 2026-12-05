// Copyright 2000-2024 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma.lang.resolve

import com.intellij.lang.javascript.modules.NodeModuleUtil
import com.intellij.lang.javascript.psi.util.JSProjectUtil
import com.intellij.openapi.progress.runBlockingCancellable
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Key
import com.intellij.openapi.util.registry.Registry
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.openapi.vfs.isFile
import com.intellij.psi.PsiElement
import com.intellij.psi.ResolveState
import com.intellij.psi.search.DelegatingGlobalSearchScope
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.search.GlobalSearchScopes
import com.intellij.psi.stubs.StubIndex
import com.intellij.psi.util.CachedValue
import com.intellij.psi.util.CachedValueProvider.Result.create
import com.intellij.psi.util.CachedValuesManager
import com.intellij.psi.util.PsiModificationTracker
import com.intellij.util.asSafely
import com.intellij.util.text.nullize
import org.intellij.prisma.ide.config.PrismaConfigManager
import org.intellij.prisma.ide.indexing.PRISMA_ENTITIES_INDEX_KEY
import org.intellij.prisma.ide.indexing.PRISMA_KEY_VALUE_DECL_INDEX_KEY
import org.intellij.prisma.lang.PrismaConstants
import org.intellij.prisma.lang.PrismaFileType
import org.intellij.prisma.lang.prismaDialect
import org.intellij.prisma.lang.psi.PrismaArrayExpression
import org.intellij.prisma.lang.psi.PrismaDatasourceDeclaration
import org.intellij.prisma.lang.psi.PrismaEntityDeclaration
import org.intellij.prisma.lang.psi.PrismaFile
import org.intellij.prisma.lang.psi.PrismaKeyValue
import org.intellij.prisma.lang.psi.PrismaKeyValueDeclaration
import org.intellij.prisma.lang.psi.PrismaLiteralExpression
import java.util.concurrent.ConcurrentHashMap

fun <T : Any> computeWithSchemaScopedCache(
  context: PsiElement,
  key: Key<CachedValue<ConcurrentHashMap<GlobalSearchScope, T>>>,
  provider: (context: PsiElement, scope: GlobalSearchScope) -> T,
): T {
  val project = context.project
  val cachedValuesManager = CachedValuesManager.getManager(project)
  val cache = cachedValuesManager.getCachedValue(project, key, {
    create(ConcurrentHashMap<GlobalSearchScope, T>(), PsiModificationTracker.MODIFICATION_COUNT)
  }, false)

  val scope = getSchemaScope(context)
  cache[scope]?.let { return it }

  val data = provider(context, scope)
  return cache.getOrPut(scope) { data }
}

fun <T : Any> createSchemaScopedCacheKey(name: String): Key<CachedValue<ConcurrentHashMap<GlobalSearchScope, T>>> =
  Key.create("prisma.schema.scoped.cache.$name")

private val schemaNamesCacheKey = createSchemaScopedCacheKey<Map<String, PsiElement>>("schemaNames")

internal fun gatherSchemaNames(context: PsiElement): Map<String, PsiElement> {
  return computeWithSchemaScopedCache(context, schemaNamesCacheKey) { _, _ ->
    val processor = PrismaProcessor()
    processKeyValueDeclarations(context.project, processor, getSchemaScope(context))
    val schemaNames = mutableMapOf<String, PsiElement>()
    for (declaration in processor.getResults()) {
      if (declaration is PrismaDatasourceDeclaration) {
        declaration.findMemberByName(PrismaConstants.DatasourceFields.SCHEMAS).asSafely<PrismaKeyValue>()
          ?.expression?.asSafely<PrismaArrayExpression>()?.expressionList?.asSequence()
          ?.filterIsInstance<PrismaLiteralExpression>()
          ?.map { it.value?.asSafely<String>()?.nullize(true) to it }
          ?.filter { it.first != null }
          ?.forEach { schemaNames[it.first!!] = it.second }
      }
    }
    schemaNames
  }
}

/**
 * The entity declarations of the schema of [element], the declarations of its file first.
 * With a [name], gives only the declarations of that name.
 * Another file of the schema gives its declarations only when it has the dialect of the file of [element].
 * The sequence reads the other files after the last declaration of the file, so a consumer that stops earlier reads no index.
 */
fun findEntityDeclarations(element: PsiElement, name: String?): Sequence<PrismaEntityDeclaration> = sequence {
  val file = element.containingFile
  if (file is PrismaFile) {
    yieldAll(if (name != null) file.findEntityDeclarations(name) else file.entityDeclarations)
  }

  val project = element.project
  val scope = getSchemaScopeWithoutCurrentFile(element)
  val dialect = file.prismaDialect
  val keys = if (name != null) listOf(name) else StubIndex.getInstance().getAllKeys(PRISMA_ENTITIES_INDEX_KEY, project)
  for (key in keys) {
    for (declaration in StubIndex.getElements(PRISMA_ENTITIES_INDEX_KEY, key, project, scope, PrismaEntityDeclaration::class.java)) {
      if (declaration.containingFile.prismaDialect == dialect) yield(declaration)
    }
  }
}

fun processKeyValueDeclarations(
  project: Project,
  processor: PrismaProcessor,
  scope: GlobalSearchScope,
): Boolean {
  for (key in StubIndex.getInstance().getAllKeys(PRISMA_KEY_VALUE_DECL_INDEX_KEY, project)) {
    for (declaration in StubIndex.getElements(PRISMA_KEY_VALUE_DECL_INDEX_KEY, key, project, scope,
                                              PrismaKeyValueDeclaration::class.java)) {
      if (!processor.execute(declaration, ResolveState.initial())) return false
    }
  }
  return true
}

fun getSchemaScope(context: PsiElement): GlobalSearchScope {
  val psiFile = context.containingFile

  return CachedValuesManager.getCachedValue(psiFile) {
    create(
      buildSchemaScope(psiFile.project, getPhysicalFile(psiFile)) ?: GlobalSearchScope.fileScope(psiFile),
      VirtualFileManager.VFS_STRUCTURE_MODIFICATIONS,
    )
  }
}

fun getSchemaScopeWithoutCurrentFile(context: PsiElement): GlobalSearchScope =
  GlobalSearchScope
    .notScope(GlobalSearchScope.fileScope(context.project, getPhysicalFile(context)))
    .intersectWith(getSchemaScope(context))

private fun buildSchemaScope(project: Project, file: VirtualFile): GlobalSearchScope? {
  val rootDirectory = findSchemaRoot(project, file) ?: return null
  val directoryScope = GlobalSearchScopes.directoryScope(project, rootDirectory, true)
  val includeNodeModules = Registry.`is`("prisma.scope.include.node.modules")

  return object : DelegatingGlobalSearchScope(project, directoryScope) {
    override fun contains(file: VirtualFile): Boolean {
      return super.contains(file) && (includeNodeModules || !NodeModuleUtil.hasNodeModulesDirInPath(file, rootDirectory))
    }
  }
}

private fun findSchemaRoot(project: Project, file: VirtualFile): VirtualFile? {
  val schemaPath = runBlockingCancellable {
    PrismaConfigManager.getInstance(project).getConfigForFile(file)?.resolveSchemaPath()
  }

  if (schemaPath != null) {
    return if (schemaPath.isDirectory) schemaPath else schemaPath.parent
  }

  // legacy algorithm as a fallback
  var root: VirtualFile? = null
  var lastDir: VirtualFile? = null

  JSProjectUtil.processDirectoriesUpToContentRoot(project, file) {
    if (it.name == "schema" && it.parent.name == "prisma" ||
        it.children.none { file -> file.isFile && file.extension == PrismaFileType.defaultExtension }) {
      root = it
      false
    }
    else {
      lastDir = it
      true
    }
  }

  return root ?: lastDir
}

private fun getPhysicalFile(context: PsiElement) =
  context.containingFile.originalFile.viewProvider.virtualFile
