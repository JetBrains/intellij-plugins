package com.intellij.lang.javascript.frameworks.nextjs.references

import com.intellij.lang.javascript.frameworks.nextjs.isNextJsContext
import com.intellij.lang.javascript.frameworks.nextjs.references.NextJsDirectFileReferenceResolver.RoutingType
import com.intellij.openapi.application.QueryExecutorBase
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiDirectory
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiReference
import com.intellij.psi.PsiReferenceWrapper
import com.intellij.psi.PsiReferencesWrapper
import com.intellij.psi.impl.source.resolve.reference.impl.providers.FileReference
import com.intellij.psi.impl.source.resolve.reference.impl.providers.FileReferenceSet
import com.intellij.psi.search.RequestResultProcessor
import com.intellij.psi.search.UsageSearchContext
import com.intellij.psi.search.searches.ReferencesSearch
import com.intellij.util.Processor

/**
 * Finds the Next.js links to a directory that the search by the directory name does not find:
 * - the last segment of a link resolves to the `page` file of the directory, such as `/about` for `app/about/page.tsx`;
 * - a segment for a dynamic directory holds a value, such as `1` for `[id]`;
 * - a link does not contain a route group or a slot, such as `/cart` for `app/(shop)/cart`.
 *
 * A move and a rename of a directory update only the references that the reference search finds, so these links need this searcher.
 */
internal class NextJsRouteReferenceSearcher : QueryExecutorBase<PsiReference, ReferencesSearch.SearchParameters>(true) {
  override fun processQuery(queryParameters: ReferencesSearch.SearchParameters, consumer: Processor<in PsiReference>) {
    val directory = queryParameters.elementToSearch as? PsiDirectory ?: return
    val file = directory.virtualFile
    val routingRoot = generateSequence(file.parent) { it.parent }.firstOrNull { RoutingType.of(it) != RoutingType.NO_ROUTING } ?: return
    if (!isNextJsContext(file, directory.project)) return

    val scope = queryParameters.effectiveSearchScope
    val optimizer = queryParameters.optimizer
    if (isStaticRouteName(file.name)) {
      if (RoutingType.of(routingRoot) != RoutingType.APP) return
      val page = file.children.find { !it.isDirectory && it.nameWithoutExtension == APP_ROUTER_LEAF_FILE } ?: return
      val pageFile = directory.manager.findFile(page) ?: return
      // The link text contains the directory name, and its last segment resolves to the `page` file.
      optimizer.searchWord(routeName(file.name), scope, false, pageFile)
      return
    }

    val processor = RouteReferenceProcessor(directory)
    for (word in searchWords(file, routingRoot)) {
      optimizer.searchWord(word, scope, SEARCH_CONTEXT, false, directory, processor)
    }
  }

  /**
   * A link to a dynamic directory, a route group or a slot does not contain the directory name.
   * The words are the nearest static directory above it, or else the static directories below it.
   */
  private fun searchWords(directory: VirtualFile, routingRoot: VirtualFile): Set<String> {
    val staticParent = generateSequence(directory.parent) { it.parent }
      .takeWhile { it != routingRoot }
      .firstOrNull { isStaticRouteName(it.name) }
    if (staticParent != null) return setOf(routeName(staticParent.name))
    return staticChildNames(directory)
  }

  private fun staticChildNames(directory: VirtualFile): Set<String> {
    return directory.children
      .filter { it.isDirectory && !it.name.startsWith("_") }
      .flatMapTo(mutableSetOf()) { if (isStaticRouteName(it.name)) setOf(routeName(it.name)) else staticChildNames(it) }
  }
}

/**
 * Gives the first reference of a link that resolves to the directory or to a file in it.
 * The references before it resolve to the directories above the directory.
 */
private class RouteReferenceProcessor(private val directory: PsiDirectory) : RequestResultProcessor(directory) {
  private val resolverProvider = NextJsPathReferenceResolverProvider()

  override fun processTextOccurrence(element: PsiElement, offsetInElement: Int, consumer: Processor<in PsiReference>): Boolean {
    if (!directory.isValid) return false
    if (!resolverProvider.accept(element)) return true

    // A path reference provider wraps the file references of a link into a `PsiDynaReference`.
    val referenceSets = element.references
      .flatMap { if (it is PsiReferencesWrapper) it.references else listOf(it) }
      .filterIsInstance<FileReference>()
      .map { it.fileReferenceSet }
      .distinct()
    for (referenceSet in referenceSets) {
      val reference = findReferenceInDirectory(referenceSet) ?: continue
      if (!consumer.process(reference)) return false
    }
    return true
  }

  private fun findReferenceInDirectory(referenceSet: FileReferenceSet): PsiReference? {
    for (reference in referenceSet.allReferences) {
      val resolved = reference.resolve()?.virtualFile ?: return null
      if (VfsUtilCore.isAncestor(directory.virtualFile, resolved, false)) {
        return NextJsRouteReference(reference, resolved, directory.virtualFile)
      }
    }
    return null
  }
}

/**
 * A link that reaches [directory] by a segment that is not the directory name.
 * A rename of [directory] keeps the link, because the URL path does not contain the name.
 * A move binds the link to [resolvedFile], the file that the segment reaches, so the segment keeps its text.
 */
private class NextJsRouteReference(
  reference: FileReference,
  private val resolvedFile: VirtualFile,
  private val directory: VirtualFile,
) : PsiReferenceWrapper(reference) {
  override fun bindToElement(element: PsiElement): PsiElement? {
    val manager = element.manager
    val target = when {
      !resolvedFile.isValid -> null
      resolvedFile.isDirectory -> manager.findDirectory(resolvedFile)
      else -> manager.findFile(resolvedFile)
    }
    return super.bindToElement(target ?: element)
  }

  override fun handleElementRename(newElementName: String): PsiElement = element

  override fun isReferenceTo(element: PsiElement): Boolean {
    return element is PsiDirectory && element.virtualFile == directory || super.isReferenceTo(element)
  }
}

private const val SEARCH_CONTEXT: Short =
  (UsageSearchContext.IN_CODE.toInt() or UsageSearchContext.IN_FOREIGN_LANGUAGES.toInt() or UsageSearchContext.IN_STRINGS.toInt()).toShort()

/** A directory that gives its name to the URL path: not dynamic, not a route group and not a slot. */
private fun isStaticRouteName(name: String): Boolean = !name.isDynamicSegment() && !isGroupOrSlotName(name)

/** The URL segment of a static directory: an interception directory such as `(.)photo` gives `photo`. */
private fun routeName(name: String): String = interceptionMarkers.find { name.startsWith(it) }?.let { name.removePrefix(it) } ?: name
