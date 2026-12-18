package org.jetbrains.vuejs.editor

import com.intellij.codeInsight.daemon.impl.HighlightInfo
import com.intellij.codeInsight.daemon.impl.HighlightInfoFilter
import com.intellij.codeInsight.daemon.impl.IntentionActionFilter
import com.intellij.codeInsight.daemon.impl.analysis.DefaultHighlightingSettingProvider
import com.intellij.codeInsight.daemon.impl.analysis.FileHighlightingSetting
import com.intellij.codeInsight.intention.IntentionAction
import com.intellij.ide.plugins.PluginManagerCore
import com.intellij.ide.plugins.PluginModuleId
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.lang.injection.InjectedLanguageManager
import com.intellij.openapi.extensions.PluginId
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Condition
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.PsiFile
import com.intellij.psi.SyntaxTraverser
import org.jetbrains.annotations.ApiStatus
import org.jetbrains.vuejs.lang.html.VueFileType

internal const val VUE_PLUGIN_ID: String = "org.jetbrains.plugins.vue"

/** The content module of `org.jetbrains.plugins.vue` that gives the full Vue support. */
private const val VUE_BACKEND_MODULE: String = "intellij.vuejs.backend"

/**
 * The state of the full Vue support in the current plugin set.
 *
 * Only [FULL] gives the full Vue support. The other states keep the basic-only filters of a Vue file on.
 */
@ApiStatus.Internal
enum class VuePluginState {
  /** The plugin `org.jetbrains.plugins.vue` is not installed. */
  ABSENT,

  /** The plugin `org.jetbrains.plugins.vue` is installed, but it is not loaded. */
  DISABLED,

  /**
   * The plugin `org.jetbrains.plugins.vue` is loaded, but its module `intellij.vuejs.backend` is not.
   * In JetBrains Light, the module loads with the upgrade from `ProductMode.LIGHT_MONOLITH` to `ProductMode.MONOLITH`.
   */
  WAITING_FOR_UPGRADE,

  /**
   * The module `intellij.vuejs.backend` is loaded.
   * In a process without [BACKEND_BASELINE_MARKER_MODULE], the loaded plugin `org.jetbrains.plugins.vue` is enough.
   */
  FULL,
}

/**
 * The marker module of each product mode that runs the code analysis.
 * The JetBrains Client does not have it and never loads `intellij.vuejs.backend`, because its backend runs the analysis.
 */
private const val BACKEND_BASELINE_MARKER_MODULE: String = "intellij.platform.backend.baseline"

/**
 * Returns the state of the full Vue support in the current plugin set.
 *
 * The check reads the class loader of the module, not only the plugin set.
 * A plugin unload removes the class loader first and applies the new plugin set later.
 * Thus the check gives the new state directly after the unload of the module.
 */
@ApiStatus.Internal
fun vuePluginState(): VuePluginState {
  val backendModuleId = PluginModuleId.getId(VUE_BACKEND_MODULE, PluginModuleId.JETBRAINS_NAMESPACE)
  val backendModule = PluginManagerCore.getPluginSet().findEnabledModule(backendModuleId)
  val pluginId = PluginId.getId(VUE_PLUGIN_ID)
  return when {
    backendModule != null && PluginManagerCore.isLoaded(backendModule) -> VuePluginState.FULL
    PluginManagerCore.isLoaded(pluginId) && !runsCodeAnalysis() -> VuePluginState.FULL
    PluginManagerCore.isLoaded(pluginId) -> VuePluginState.WAITING_FOR_UPGRADE
    PluginManagerCore.getPlugin(pluginId) == null -> VuePluginState.ABSENT
    else -> VuePluginState.DISABLED
  }
}

private fun runsCodeAnalysis(): Boolean {
  val markerModuleId = PluginModuleId.getId(BACKEND_BASELINE_MARKER_MODULE, PluginModuleId.JETBRAINS_NAMESPACE)
  return PluginManagerCore.getPluginSet().findEnabledModule(markerModuleId) != null
}

/** Returns `true` when the module `intellij.vuejs.backend` is loaded, see [VuePluginState.FULL]. */
@ApiStatus.Internal
fun isFullVueLoaded(): Boolean = vuePluginState() == VuePluginState.FULL

@ApiStatus.Internal
fun isBasicOnlyVueFile(file: VirtualFile?): Boolean =
  file?.fileType === VueFileType && !isFullVueLoaded()

@ApiStatus.Internal
fun isBasicOnlyVueFile(file: PsiFile?): Boolean {
  if (file == null) return false

  val topLevelFile = InjectedLanguageManager.getInstance(file.project).getTopLevelFile(file).originalFile
  return isBasicOnlyVueFile(topLevelFile.virtualFile)
}

@ApiStatus.Internal
class VueBasicHighlightingSettingProvider : DefaultHighlightingSettingProvider(), DumbAware {
  override fun getDefaultSetting(project: Project, file: VirtualFile): FileHighlightingSetting? =
    if (isBasicOnlyVueFile(file)) FileHighlightingSetting.SKIP_INSPECTION else null
}

@ApiStatus.Internal
class VueBasicHighlightInfoFilter : HighlightInfoFilter {
  override fun accept(highlightInfo: HighlightInfo, psiFile: PsiFile?): Boolean {
    if (psiFile == null || !isBasicOnlyVueFile(psiFile)) return true

    when (highlightInfo.severity) {
      HighlightSeverity.ERROR, HighlightSeverity.WARNING, HighlightSeverity.WEAK_WARNING -> {
        val offset = highlightInfo.startOffset
        if (offset < 0) return false
        return SyntaxTraverser.psiTraverser(psiFile)
          .onRange(TextRange.from(offset, 0))
          .filter(PsiErrorElement::class.java)
          .any { it.textRange.startOffset == offset }
      }
      else -> return true
    }
  }
}

@ApiStatus.Internal
class VueBasicIntentionActionFilter : IntentionActionFilter {
  override fun accept(intentionAction: IntentionAction, psiFile: PsiFile?): Boolean = !isBasicOnlyVueFile(psiFile)
}

@ApiStatus.Internal
class VueBasicRenameVeto : Condition<PsiElement> {
  override fun value(element: PsiElement): Boolean = isBasicOnlyVueFile(element.containingFile)
}