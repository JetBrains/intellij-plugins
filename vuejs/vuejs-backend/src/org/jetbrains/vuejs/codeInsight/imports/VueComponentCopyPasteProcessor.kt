// Copyright 2000-2024 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.codeInsight.imports

import com.intellij.lang.Language
import com.intellij.lang.ecmascript6.editor.ES6CopyPasteProcessorBase
import com.intellij.lang.ecmascript6.psi.ES6ImportExportDeclarationPart
import com.intellij.lang.ecmascript6.psi.impl.ES6ImportPsiUtil
import com.intellij.lang.ecmascript6.psi.impl.ES6ImportPsiUtil.CreateImportExportInfo
import com.intellij.lang.ecmascript6.refactoring.ES6ReferenceExpressionsInfo
import com.intellij.lang.javascript.editor.JSCopyPasteService
import com.intellij.lang.javascript.psi.JSElement
import com.intellij.lang.javascript.psi.JSExecutionScope
import com.intellij.lang.javascript.psi.JSRecursiveWalkingElementVisitor
import com.intellij.lang.javascript.psi.impl.JSEmbeddedContentImpl
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil
import com.intellij.lang.javascript.psi.util.JSStubBasedPsiTreeUtil
import com.intellij.lang.javascript.settings.JSApplicationSettings
import com.intellij.openapi.application.WriteAction
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.util.io.FileUtil
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.XmlRecursiveElementWalkingVisitor
import com.intellij.psi.createSmartPointer
import com.intellij.psi.util.PsiUtilCore
import com.intellij.psi.util.parentOfTypes
import com.intellij.psi.xml.XmlElement
import com.intellij.psi.xml.XmlTag
import com.intellij.util.concurrency.ThreadingAssertions
import com.intellij.util.concurrency.annotations.RequiresBackgroundThread
import com.intellij.util.concurrency.annotations.RequiresEdt
import com.intellij.util.concurrency.annotations.RequiresReadLock
import com.intellij.xml.util.XmlTagUtil
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import org.jetbrains.vuejs.VueBundle
import org.jetbrains.vuejs.codeInsight.imports.VueComponentCopyPasteProcessor.VueComponentImportsTransferableData
import org.jetbrains.vuejs.codeInsight.toAsset
import org.jetbrains.vuejs.editor.VueComponentSourceEdit
import org.jetbrains.vuejs.index.findModule
import org.jetbrains.vuejs.lang.LangMode
import org.jetbrains.vuejs.lang.html.VueFile
import org.jetbrains.vuejs.model.VueComponent
import org.jetbrains.vuejs.model.VueModelManager
import org.jetbrains.vuejs.model.VueModelVisitor
import org.jetbrains.vuejs.model.VueNamedComponent
import org.jetbrains.vuejs.model.source.COMPONENTS_PROP
import java.awt.datatransfer.DataFlavor
import com.intellij.openapi.util.Pair as OpenApiPair

class VueComponentCopyPasteProcessor : ES6CopyPasteProcessorBase<VueComponentImportsTransferableData>() {

  override val dataFlavor: DataFlavor
    get() = VUE_COMPONENT_IMPORTS_FLAVOR

  @RequiresEdt(generateAssertion = false /* IJPL-115548 */)
  override fun isAcceptableCopyContext(file: PsiFile, contextElements: List<PsiElement>): Boolean {
    val settings = JSApplicationSettings.getInstance()
    return file is VueFile
           && file.langMode
             .let {
               (it == LangMode.HAS_TS && settings.isUseTypeScriptAutoImport)
               || (it != LangMode.HAS_TS && settings.isUseJavaScriptAutoImport)
             }
  }

  @RequiresEdt
  override fun isAcceptablePasteContext(context: PsiElement): Boolean =
    context.containingFile is VueFile
    && context.parentOfTypes(JSExecutionScope::class, XmlTag::class, PsiFile::class, withSelf = true)
      .let { (it !is JSExecutionScope || it is XmlElement) && it != null }

  @RequiresEdt(generateAssertion = false /* IJPL-115548 */)
  override fun hasUnsupportedContentInCopyContext(parent: PsiElement, textRange: TextRange): Boolean {
    var result = false
    parent.acceptChildren(object : JSRecursiveWalkingElementVisitor() {
      override fun visitJSElement(node: JSElement) {
        if (node is JSEmbeddedContentImpl && textRange.intersects(node.textRange)) {
          result = true
          stopWalking()
        }
      }
    })
    return result && isAcceptablePasteContext(parent)
  }

  @RequiresEdt
  override fun getExportScope(file: PsiFile, caret: Int): PsiElement? =
    super.getExportScope(file, caret)
    ?: WriteAction.compute<PsiElement, Throwable> {
      VueComponentSourceEdit.getOrCreateScriptScope(VueModelManager.findEnclosingContainer(file))
    }

  @RequiresEdt(generateAssertion = false /* IJPL-115548 */)
  override fun collectTransferableData(
    rangesWithParents: List<Pair<PsiElement, TextRange>>,
    project: Project,
  ): VueComponentImportsTransferableData? {
    val scriptSetup = findModule(rangesWithParents[0].first, true)
    if (scriptSetup != null) {
      val componentFile = rangesWithParents[0].first.containingFile as? VueFile ?: return null
      val componentName = toAsset(FileUtil.getNameWithoutExtension(componentFile.name), true)
      val importedNames = mutableSetOf<String>()
      var includesComponent = false
      rangesWithParents.forEach { (parent, range) ->
        parent.accept(object : XmlRecursiveElementWalkingVisitor() {
          override fun visitXmlTag(tag: XmlTag) {
            super.visitXmlTag(tag)
            if (XmlTagUtil.getStartTagRange(tag)?.let { range.intersects(it) } == true) {
              val capitalizedName = toAsset(tag.name, true)
              if (capitalizedName == componentName) {
                includesComponent = true
              }
              else {
                importedNames.add(capitalizedName)
              }
            }
          }
        })
      }
      if (importedNames.isEmpty() && !includesComponent) return null

      val scriptSetupPointer = scriptSetup.createSmartPointer()
      val componentFilePointer = componentFile.createSmartPointer()
      val ranges = rangesWithParents.map { it.second }
      val importedElementsDeferred = CompletableDeferred<List<ImportedElement>>()
      project.service<JSCopyPasteService>().scheduleOnCopyProcessing(importedElementsDeferred, emptyList()) {
        val scriptSetup = scriptSetupPointer.dereference() ?: return@scheduleOnCopyProcessing emptyList()
        val componentFile = componentFilePointer.dereference() ?: return@scheduleOnCopyProcessing emptyList()
        val elements = mutableListOf<OpenApiPair<String, ES6ImportExportDeclarationPart>>()
        importedNames.forEach { importedName ->
          val source = JSStubBasedPsiTreeUtil.resolveLocally(importedName, scriptSetup, false)
          if (source is ES6ImportExportDeclarationPart) {
            elements.add(OpenApiPair(importedName, source))
          }
        }
        val importedElements = mutableSetOf<ImportedElement>()
        if (includesComponent) {
          createImportedElementForComponentFile(componentFile, componentName)?.let { importedElements.add(it) }
        }
        importedElements.addAll(toImportedElements(listOf(ES6ReferenceExpressionsInfo.getInfoForImportDeclarations(elements)), ranges))
        importedElements.toList()
      }
      return VueComponentImportsTransferableData(importedElementsDeferred, null, emptyList())
    }
    else {
      val components = mutableSetOf<String>()
      rangesWithParents.forEach { (parent, range) ->
        parent.accept(object : XmlRecursiveElementWalkingVisitor() {
          override fun visitXmlTag(tag: XmlTag) {
            super.visitXmlTag(tag)
            if (XmlTagUtil.getStartTagRange(tag)?.let { range.intersects(it) } == true) {
              components.add(toAsset(tag.name, true))
            }
          }
        })
      }
      val path = PsiUtilCore.getVirtualFile(rangesWithParents[0].first)?.path
      return if (path != null && components.isNotEmpty())
        VueComponentImportsTransferableData(CompletableDeferred(emptyList()), path, components.toList())
      else null
    }
  }

  @RequiresEdt(generateAssertion = false /* IJPL-115548 */)
  override fun createTransferableData(importedElementsDeferred: Deferred<List<ImportedElement>>): VueComponentImportsTransferableData =
    throw UnsupportedOperationException()

  @RequiresEdt
  override fun processTransferableData(
    values: List<VueComponentImportsTransferableData>,
    exportScope: PsiElement,
    pasteContext: PsiElement,
    pasteContextLanguage: Language,
  ) {
    val originFilePath = values.firstNotNullOfOrNull { it.originFilePath }
    if (originFilePath == null) {
      super.processTransferableData(values, exportScope, pasteContext, pasteContextLanguage)
    }
    else {
      processComponentsFromOriginContext(pasteContext, exportScope,
                                         originFilePath, values.flatMapTo(HashSet()) { it.components })
    }
  }

  @RequiresReadLock(generateAssertion = false /* IJPL-115548 */)
  @RequiresBackgroundThread(generateAssertion = false /* IJPL-115548 */)
  override fun prepareInsertingRequiredImports(
    pasteContext: PsiElement,
    data: VueComponentImportsTransferableData,
    destinationModule: PsiElement,
    imports: List<ImportedElement>,
    resolvedImports: Collection<OpenApiPair<CreateImportExportInfo, PsiElement>>,
    pasteContextLanguage: Language,
  ): () -> Unit = {
    // It looks like we can't prepare imports in advance
    // because we might need to create some code in the write action.
    insertRequiredImports(pasteContext, resolvedImports)
  }

  private fun insertRequiredImports(
    pasteContext: PsiElement,
    imports: Collection<OpenApiPair<CreateImportExportInfo, PsiElement>>,
  ) {
    if (imports.isEmpty()) return
    ThreadingAssertions.assertWriteAccess()
    val componentSourceEdit = VueComponentSourceEdit.create(VueModelManager.findEnclosingContainer(pasteContext)) ?: return
    val scriptScope = componentSourceEdit.getOrCreateScriptScope() ?: return
    for (import in imports) {
      val info = import.first
      val elementToImport = import.second
      val name = info.effectiveName
      if (componentSourceEdit.isScriptSetup() || componentSourceEdit.addClassicPropertyReference(COMPONENTS_PROP, name)) {
        ES6ImportPsiUtil.insertJSImport(scriptScope, info, elementToImport)
      }
    }
    componentSourceEdit.reformatChanges()
  }

  private fun processComponentsFromOriginContext(
    pasteContext: PsiElement,
    exportScope: PsiElement,
    originFilePath: String,
    fragmentComponentNames: Set<String>,
  ) {
    val pasteContextPtr = pasteContext.createSmartPointer()
    val exportScopePtr = exportScope.createSmartPointer()
    pasteContext.project.service<JSCopyPasteService>().scheduleOnPasteProcessing(
      pasteContext.containingFile,
      VueBundle.message("vue.progress.title.auto-importing-vue-components-on-paste"),
      VueBundle.message("vue.command.name.auto-import-vue-components"),
      {
        val pasteContext = pasteContextPtr.dereference() ?: return@scheduleOnPasteProcessing emptyList()
        val exportScope = exportScopePtr.dereference() ?: return@scheduleOnPasteProcessing emptyList()
        val resolveScope = JSResolveUtil.getResolveScope(exportScope)
        val sourceComponentFile = findFile(originFilePath, exportScope, resolveScope) as? VueFile
                                  ?: return@scheduleOnPasteProcessing emptyList()

        val sourceComponent = VueModelManager.findEnclosingContainer(sourceComponentFile)
        val destinationComponent = VueModelManager.findEnclosingContainer(pasteContext)

        val destinationComponents = mutableSetOf<String>()
        destinationComponent.acceptEntities(object : VueModelVisitor() {
          override fun visitComponent(component: VueNamedComponent, proximity: Proximity): Boolean {
            destinationComponents.add(toAsset(component.name, true))
            return true
          }
        })

        val toImport = mutableMapOf<String, VueComponent>()
        sourceComponent.acceptEntities(object : VueModelVisitor() {
          override fun visitComponent(component: VueNamedComponent, proximity: Proximity): Boolean {
            val capitalizedName = toAsset(component.name, true)
            if (fragmentComponentNames.contains(capitalizedName) && !destinationComponents.contains(capitalizedName)) {
              toImport.putIfAbsent(component.name, component)
            }
            return true
          }
        })

        val elements = mutableListOf<OpenApiPair<String, ES6ImportExportDeclarationPart>>()
        val result = mutableSetOf<ImportedElement>()
        toImport.entries.forEach { (capitalizedName, component) ->
          val source = component.elementToImport
          if (source is ES6ImportExportDeclarationPart) {
            elements.add(OpenApiPair(capitalizedName, source))
          }
          else if (source is VueFile) {
            createImportedElementForComponentFile(source, capitalizedName)
              ?.let { result.add(it) }
          }
        }
        result.addAll(toImportedElements(listOf(ES6ReferenceExpressionsInfo.getInfoForImportDeclarations(elements)), emptyList()))
        result.mapNotNull {
          resolveImportedElement(it, exportScope, resolveScope)
            ?.let { el ->
              OpenApiPair(el.first, el.second)
            }
        }
      }, { elementsToImport ->
        val pasteContext = pasteContextPtr.dereference() ?: return@scheduleOnPasteProcessing
        insertRequiredImports(pasteContext, elementsToImport.mapNotNull { info ->
          info.second?.let { OpenApiPair(info.first, it) }
        })
      }
    )
  }

  private fun createImportedElementForComponentFile(
    file: VueFile,
    capitalizedName: String,
  ): ImportedElement? {
    val path = getModuleNameOrPath(file)
    return if (path != null && capitalizedName.isNotBlank())
      ImportedElement(path, CreateImportExportInfo(capitalizedName, ES6ImportPsiUtil.ImportExportType.DEFAULT), false)
    else null
  }

  class VueComponentImportsTransferableData(
    importedElementsDeferred: Deferred<List<ImportedElement>>,
    val originFilePath: String?,
    val components: List<String>,
  ) : ES6ImportsTransferableDataBase(importedElementsDeferred) {
    override fun getFlavor(): DataFlavor {
      return VUE_COMPONENT_IMPORTS_FLAVOR
    }
  }
}

private val VUE_COMPONENT_IMPORTS_FLAVOR = DataFlavor(VueComponentImportsTransferableData::class.java, "vue component imports")