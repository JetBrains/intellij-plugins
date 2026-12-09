package com.intellij.lang.javascript.frameworks.nextjs.references

import com.intellij.lang.javascript.config.JSDirectFileReferenceResolver
import com.intellij.lang.javascript.config.JSDirectFileReferenceResolverProvider
import com.intellij.lang.javascript.config.JSImportResolveContext
import com.intellij.lang.javascript.frameworks.modules.JSPathResolution
import com.intellij.lang.javascript.frameworks.modules.resolver.JSParsedPathElement
import com.intellij.lang.javascript.frameworks.nextjs.isNextJsContext
import com.intellij.lang.javascript.modules.NodeModuleUtil
import com.intellij.lang.javascript.patterns.JSPatterns
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.isFile
import com.intellij.openapi.vfs.newvfs.impl.FsRoot
import com.intellij.psi.PsiElement
import com.intellij.psi.xml.XmlAttributeValue

internal class NextJsPathReferenceResolverProvider : JSDirectFileReferenceResolverProvider {
  override fun accept(element: PsiElement): Boolean {
    return (element is XmlAttributeValue || JSPatterns.jsLiteral().inJSXEmbeddedContent().accepts(element)) && isNextJsContext(element)
  }

  override fun provideResolver(element: PsiElement, resolveContext: JSImportResolveContext): JSDirectFileReferenceResolver {
    return NextJsDirectFileReferenceResolver(element, resolveContext)
  }
}

class NextJsDirectFileReferenceResolver(
  private val element: PsiElement,
  private val resolveContext: JSImportResolveContext,
) : JSDirectFileReferenceResolver {
  private var myCatchAllFolder: VirtualFile? = null

  override fun resolveDirectFile(moduleName: String, contextFile: VirtualFile): JSPathResolution {
    var result = JSPathResolution.EMPTY
    val pathElements = JSParsedPathElement.parseReferenceText(moduleName, false)
    routingRoots(moduleName, contextFile)
      .forEach {
        ProgressManager.checkCanceled()
        val resolved = resolveRoot(it, pathElements, moduleName.endsWith("/"))
        if (!resolved.isFullChainResolved) {
          val currentSize = result.size()
          result = if (resolved.size() > currentSize) resolved else result
        }
        else {
          result = resolved
        }
      }

    return result
  }

  /**
   * Gives the URL path of [target] by the rules of `normalizeAppPath` in Next.js for the App Router,
   * and of `getPageFromPath` for the Pages Router.
   * A dynamic segment of the URL path keeps its value from [pathPrefix].
   */
  override fun getPathForBind(pathPrefix: String, target: VirtualFile, contextFile: VirtualFile): String? {
    val root = routingRoots(pathPrefix, contextFile)
                 .filter { VfsUtilCore.isAncestor(it, target, true) }
                 .maxByOrNull { it.path.length } ?: return null
    val routingType = RoutingType.of(root)
    val directories = generateSequence(if (target.isDirectory) target else target.parent) { it.parent }
      .takeWhile { it != root }
      .toList()
      .asReversed()
    // The resolve skips a private folder and a reserved file, such as `_components` or `_app.tsx`.
    if (directories.any { it.name.startsWith("_") } || target.name.startsWith("_")) return null

    val oldSegments = JSParsedPathElement.parseReferenceText(pathPrefix, false).map { it.text }.filter { it.isNotEmpty() }
    val routeSegments = when (routingType) {
      RoutingType.APP -> appRouteSegments(directories) ?: return null
      RoutingType.PAGES -> directories.map { RouteSegment(it.name, it) }
      RoutingType.NO_ROUTING -> return null
    }
    val fileSegment = if (target.isDirectory) null else fileRouteSegment(target, oldSegments.lastOrNull(), routingType)
    // The directories above the moved directory keep their place, so the current path still resolves to them.
    val oldChain = resolveDirectFile(pathPrefix, contextFile).chain

    val segments = routeSegments + listOfNotNull(fileSegment?.let { RouteSegment(it, target) })
    return "/" + keepDynamicValues(segments, oldSegments, oldChain).joinToString("/")
  }

  /**
   * Applies `normalizeAppPath` and `extractInterceptionRouteInformation` of Next.js to the directories of a path in the `app` directory.
   *
   * @return `null` for an interception route that goes above the `app` directory
   */
  private fun appRouteSegments(directories: List<VirtualFile>): List<RouteSegment>? {
    val result = mutableListOf<RouteSegment>()
    for (directory in directories) {
      val name = directory.name
      if (isGroupOrSlotName(name)) continue
      val marker = interceptionMarkers.find { name.startsWith(it) }
      when (marker) {
        null -> {}
        "(.)" -> {}
        "(..)" -> if (result.isEmpty()) return null else result.removeAt(result.lastIndex)
        "(..)(..)" -> if (result.size < 2) return null else repeat(2) { result.removeAt(result.lastIndex) }
        "(...)" -> result.clear()
      }
      result.add(RouteSegment(if (marker == null) name else name.removePrefix(marker), directory))
    }
    return result
  }

  /**
   * Gives the URL segment of a file, or `null` when the file is the leaf of its directory, such as `page.tsx` or `index.tsx`.
   * The resolve also accepts a file by its name, so the segment keeps the form of [oldSegment] when [oldSegment] names the file.
   */
  private fun fileRouteSegment(target: VirtualFile, oldSegment: String?, routingType: RoutingType): String? {
    val nameWithoutExtension = target.nameWithoutExtension
    return when (oldSegment) {
      target.name -> target.name
      nameWithoutExtension -> nameWithoutExtension
      else -> if (nameWithoutExtension in routingType.leafFileNames) null else nameWithoutExtension
    }
  }

  /**
   * Puts the values of [oldSegments] in the place of the dynamic segments of [routeSegments], such as `en` for `[locale]`.
   * A dynamic segment takes the old segments that [oldChain] resolves to its file.
   * When the old path does not resolve to the file, the segment takes the old segment at the same place from the end.
   * The fallback works because a move keeps the segments below the moved directory.
   */
  private fun keepDynamicValues(routeSegments: List<RouteSegment>, oldSegments: List<String>, oldChain: List<VirtualFile>): List<String> {
    val unresolvedOldSegments = oldSegments.drop(oldChain.size)
    val offset = unresolvedOldSegments.size - routeSegments.size
    return routeSegments.flatMapIndexed { i, segment ->
      if (!segment.text.isDynamicSegment()) return@flatMapIndexed listOf(segment.text)

      val values = oldSegments.filterIndexed { j, _ -> oldChain.getOrNull(j)?.let { segment.isResolvedBy(it) } == true }
      when {
        catchAllNamePattern.matches(segment.text) -> values.ifEmpty { catchAllFallback(routeSegments, i, unresolvedOldSegments) }
        values.isNotEmpty() -> listOf(values.first())
        else -> listOf(unresolvedOldSegments.getOrNull(i + offset) ?: segment.text)
      }
    }
  }

  /**
   * A catch-all segment is the last segment of a route.
   * Without a resolved old segment, it takes the old segments after the static segment before it.
   */
  private fun catchAllFallback(routeSegments: List<RouteSegment>, index: Int, unresolvedOldSegments: List<String>): List<String> {
    val catchAll = routeSegments[index].text
    val anchor = routeSegments.getOrNull(index - 1)?.text?.takeUnless { it.isDynamicSegment() }
    val anchorIndex = if (anchor == null) -1 else unresolvedOldSegments.lastIndexOf(anchor)
    val start = if (anchorIndex >= 0) anchorIndex + 1 else (index + unresolvedOldSegments.size - routeSegments.size).coerceAtLeast(0)
    val values = unresolvedOldSegments.drop(start)
    val isOptional = catchAll.startsWith("[[")
    return if (values.isEmpty() && !isOptional) listOf(catchAll) else values
  }

  /**
   * @property file the directory of the segment, or the file for a file segment of the Pages Router, such as `[id].tsx`
   */
  private class RouteSegment(val text: String, val file: VirtualFile) {
    /** The resolve replaces a directory with its leaf file, such as `page.tsx`, so the leaf file also stands for the directory. */
    fun isResolvedBy(resolved: VirtualFile): Boolean {
      return resolved == file || !resolved.isDirectory && resolved.parent == file && resolved.nameWithoutExtension == APP_ROUTER_LEAF_FILE
    }
  }

  private fun routingRoots(moduleName: String, contextFile: VirtualFile): List<VirtualFile> {
    return resolveContext.rootsProvider.getDefaultRoots(element.project, moduleName, contextFile)
      .distinct()
      .filter { it !is FsRoot && it.name != NodeModuleUtil.NODE_MODULES && !it.name.startsWith("@") }
      .filter { RoutingType.of(it) != RoutingType.NO_ROUTING }
  }

  private fun resolveRoot(
    containingDirectory: VirtualFile,
    pathElements: Array<JSParsedPathElement>,
    isLastPathDirectory: Boolean,
  ): JSPathResolution {
    myCatchAllFolder = null
    val routingType = RoutingType.of(containingDirectory)

    if (routingType == RoutingType.NO_ROUTING) {
      return JSPathResolution.EMPTY
    }

    var potentialResults = mutableListOf<ResolutionResult>()
    pathElements.forEachIndexed { i, pathElement ->
      val name = pathElement.text
      if (name.startsWith("$"))
        return@forEachIndexed

      myCatchAllFolder?.apply {
        potentialResults.find { it.isCatchAll }?.add(this, false)
      }

      val isLast = pathElements.lastIndex == i
      val isFirst = i == 0

      if (isFirst) {
        processElement(name, containingDirectory, containingDirectory.children, potentialResults)
      }
      else if (!isLast || !isLastPathDirectory) {
        potentialResults.toMutableList().apply {
          potentialResults.forEach {
            val lastMatched = it.lastMatched
            processElement(name, lastMatched, lastMatched.children, this)
          }
          potentialResults = this
        }
      }

      if (isLast && !isLastPathDirectory) {
        potentialResults.forEach { result ->
          val resultLast = result.lastMatched
          if (resultLast.isDirectory) {
            val children = resultLast.children
            val leafPath = children.find { child -> child.isPathLeaf(routingType) } ?: return@forEach
            if (result.isCatchAll) {
              result.replaceAll(resultLast, leafPath)
            } else {
              result.replaceLast(leafPath)
            }
          }
        }
      }

      if (potentialResults.isEmpty()) return JSPathResolution.EMPTY
    }

    myCatchAllFolder = null

    val mostSizedResults = potentialResults
      .groupBy { it.resultSize }
      .maxByOrNull { it.key }?.value
    val mostExactlySizedResult = mostSizedResults
                                   ?.maxByOrNull { it.exactMatchedSize + if (it.lastMatched.isFile) 1 else 0 }
                                   ?.result ?: emptyList()
    return JSPathResolution(mostExactlySizedResult, mostExactlySizedResult.size == pathElements.size, false)
  }

  private fun processElement(
    name: String,
    directory: VirtualFile,
    children: Array<VirtualFile>,
    results: MutableList<ResolutionResult>,
  ) {
    val groupOrSlotChildren = mutableListOf<VirtualFile>()
    val slugChildren = mutableListOf<VirtualFile>()
    var childByName: VirtualFile? = null
    children.forEach { child ->
      val childName = child.name
      val childNameWithoutExt = child.nameWithoutExtension
      if (childName.startsWith("_")) return@forEach
      when {
        childName == name || childNameWithoutExt == name || childName.isInterceptingName(name) -> childByName = child
        myCatchAllFolder == null && catchAllNamePattern.matches(childName) -> myCatchAllFolder = child
        childName.startsWith("[") -> slugChildren.add(child)
        isGroupOrSlotName(childName) -> groupOrSlotChildren.add(child)
      }
    }

    processCatchAll(results, directory)

    groupOrSlotChildren.forEach {
      processElement(name, directory, it.children, results)
    }

    slugChildren.forEach {
      updateResult(directory, it, results, false)
    }

    childByName?.apply {
      updateResult(directory, this, results, true)
    }
  }

  private fun processCatchAll(results: MutableList<ResolutionResult>, directory: VirtualFile, ) {
    val catchAllFolder = myCatchAllFolder
    if (catchAllFolder != null && results.none { it.isCatchAll }) {
      val containedResult = results.find { it.contains(directory) }?.files?.toMutableList() ?: mutableListOf()
      ResolutionResult(containedResult, true).apply {
        add(catchAllFolder, false)
        results.add(this)
      }
    }
  }

  private fun updateResult(prevChild: VirtualFile, child: VirtualFile, results: MutableList<ResolutionResult>, exactMatch: Boolean) {
    val mappedResult = results.find { !it.isCatchAll && it.containsAsLast(prevChild) }
    if (mappedResult != null) {
      mappedResult.add(child, exactMatch)
      return
    }

    val containedResult = results.find { !it.isCatchAll && it.contains(prevChild) }
    if (containedResult != null) {
      results.add(containedResult.copyWithReplaceLast(child, exactMatch))
    }
    else {
      ResolutionResult().apply {
        add(child, exactMatch)
        results.add(this)
      }
    }
  }

  private fun VirtualFile.isPathLeaf(routingType: RoutingType): Boolean {
    if (isDirectory) return false
    val myName = nameWithoutExtension
    return routingType == RoutingType.APP && APP_ROUTER_LEAF_FILE == myName
  }

  private fun String.isInterceptingName(name: String): Boolean {
    return interceptionMarkers.any { this == it + name }
  }

  /**
   * @property leafFileNames the names of the files that give the URL path of their directory.
   * `getPageFromPath` and `normalizeAppPath` of Next.js remove these names from the URL path.
   */
  enum class RoutingType(val directoryName: String, val leafFileNames: List<String>) {
    PAGES("pages", listOf("index")),
    APP("app", listOf("page", "route")),
    NO_ROUTING("", emptyList());

    companion object {
      fun of(directory: VirtualFile): RoutingType = entries.find { it != NO_ROUTING && it.directoryName == directory.name } ?: NO_ROUTING
    }
  }

  private class ResolutionResult(
    val files: MutableList<Pair<VirtualFile, Boolean>> = mutableListOf(),
    val isCatchAll: Boolean = false
  ) {
    val lastMatched: VirtualFile
      get() = files.map { it.first }.last()
    val exactMatchedSize: Int
      get() = files.filter { it.second }.size
    val resultSize: Int
      get() = files.size
    val result: List<VirtualFile>
      get() = files.map { it.first }

    fun add(file: VirtualFile, isExactMatch: Boolean) {
      files.add(Pair(file, isExactMatch))
    }

    fun contains(file: VirtualFile): Boolean {
      return files.any { it.first == file }
    }

    /**
     * Determines if the given file is the last file in the result.
     *
     * @param file The file to check.
     * @return `true` if the file is the last file in the list, `false` otherwise.
     */
    fun containsAsLast(file: VirtualFile): Boolean {
      return files.indexOfLast { it.first == file } == files.lastIndex
    }

    /**
     * Replaces last file with another file. Need to process in case of a page file existing
     *
     * @param file The file to replace with.
     */
    fun replaceLast(file: VirtualFile) {
      files[files.lastIndex] = Pair(file, true)
    }

    /**
     * Replaces all file occurrences with another file. Need to catch all processing in case of page file existing
     *
     * @param fileToReplace The file to be replaced.
     * @param fileReplaceWith The file to replace with.
     */
    fun replaceAll(fileToReplace: VirtualFile, fileReplaceWith: VirtualFile) {
      files.forEachIndexed { i, pair ->
        if (pair.first == fileToReplace) {
          files[i] = Pair(fileReplaceWith, pair.second)
        }
      }
    }

    /**
     * Creates a new instance of [ResolutionResult] by replacing the last file with a new file.
     *
     * @param file The file to replace the last file with.
     * @param isExactMatch Indicates if the new file is an exact name match.
     * @return A new [ResolutionResult] instance with the last file replaced.
     */
    fun copyWithReplaceLast(file: VirtualFile, isExactMatch: Boolean): ResolutionResult {
      val newFiles = files.toMutableList()
      newFiles[newFiles.lastIndex] = Pair(file, isExactMatch)
      return ResolutionResult(newFiles)
    }
  }
}

internal const val APP_ROUTER_LEAF_FILE = "page"

private val catchAllNamePattern = Regex("""\[{1,2}\.\.\..*""")

/** The interception markers of Next.js, in the order of `INTERCEPTION_ROUTE_MARKERS`: the first match wins. */
internal val interceptionMarkers = listOf("(..)(..)", "(.)", "(..)", "(...)")

/** A route group, such as `(marketing)`, or a parallel route slot, such as `@modal`. Next.js removes both from the URL path. */
internal fun isGroupOrSlotName(name: String): Boolean = name.startsWith("(") && name.endsWith(")") || name.startsWith("@")

internal fun String.isDynamicSegment(): Boolean = startsWith("[") && endsWith("]")