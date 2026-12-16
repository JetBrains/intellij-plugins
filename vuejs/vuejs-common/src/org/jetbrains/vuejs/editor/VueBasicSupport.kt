package org.jetbrains.vuejs.editor

import com.intellij.codeInsight.daemon.impl.HighlightInfo
import com.intellij.codeInsight.daemon.impl.HighlightInfoFilter
import com.intellij.codeInsight.daemon.impl.IntentionActionFilter
import com.intellij.codeInsight.daemon.impl.analysis.DefaultHighlightingSettingProvider
import com.intellij.codeInsight.daemon.impl.analysis.FileHighlightingSetting
import com.intellij.codeInsight.intention.IntentionAction
import com.intellij.ide.plugins.PluginManagerCore
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.lang.injection.InjectedLanguageManager
import com.intellij.openapi.Disposable
import com.intellij.openapi.extensions.PluginId
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Condition
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.PsiFile
import com.intellij.psi.SyntaxTraverser
import org.jetbrains.annotations.ApiStatus
import org.jetbrains.annotations.TestOnly
import org.jetbrains.vuejs.lang.html.VueFileType
import java.util.concurrent.ConcurrentHashMap

@ApiStatus.Internal
internal const val VUE_PLUGIN_ID = "org.jetbrains.plugins.vue"

@ApiStatus.Internal
enum class VuePluginState {
  LOADED,
  DISABLED,
  ABSENT,
}

private data class VuePluginStateOverride(val state: VuePluginState, val identity: Any)

private val testPluginStates = ConcurrentHashMap<Project, VuePluginStateOverride>()

@ApiStatus.Internal
@TestOnly
fun setVuePluginStateForTests(project: Project, state: VuePluginState, parentDisposable: Disposable) {
  val override = VuePluginStateOverride(state, Any())
  testPluginStates[project] = override
  Disposer.register(parentDisposable, Disposable { testPluginStates.remove(project, override) })
}

@ApiStatus.Internal
fun vuePluginState(project: Project): VuePluginState {
  testPluginStates[project]?.let { return it.state }

  val pluginId = PluginId.getId(VUE_PLUGIN_ID)
  return when {
    PluginManagerCore.isLoaded(pluginId) -> VuePluginState.LOADED
    PluginManagerCore.getPlugin(pluginId) == null -> VuePluginState.ABSENT
    else -> VuePluginState.DISABLED
  }
}

@ApiStatus.Internal
fun isBasicOnlyVueFile(project: Project, file: VirtualFile?): Boolean =
  file?.fileType === VueFileType && vuePluginState(project) != VuePluginState.LOADED

@ApiStatus.Internal
fun isBasicOnlyVueFile(file: PsiFile?): Boolean {
  if (file == null) return false

  val topLevelFile = InjectedLanguageManager.getInstance(file.project).getTopLevelFile(file).originalFile
  return isBasicOnlyVueFile(file.project, topLevelFile.virtualFile)
}

@ApiStatus.Internal
class VueBasicHighlightingSettingProvider : DefaultHighlightingSettingProvider(), DumbAware {
  override fun getDefaultSetting(project: Project, file: VirtualFile): FileHighlightingSetting? =
    if (isBasicOnlyVueFile(project, file)) FileHighlightingSetting.SKIP_INSPECTION else null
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