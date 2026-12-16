package org.jetbrains.vuejs.editor

import com.intellij.ide.plugins.PluginManagerConfigurable
import com.intellij.ide.plugins.PluginManagerCore
import com.intellij.openapi.extensions.PluginId
import com.intellij.openapi.fileEditor.FileEditor
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.updateSettings.impl.pluginsAdvertisement.installAndEnable
import com.intellij.openapi.util.Key
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.ui.EditorNotificationPanel
import com.intellij.ui.EditorNotificationProvider
import com.intellij.ui.EditorNotifications
import org.jetbrains.annotations.ApiStatus
import org.jetbrains.vuejs.VueBundle
import org.jetbrains.vuejs.lang.html.VueFileType
import java.util.function.Function
import javax.swing.JComponent

private const val VUE_PLUGIN_ID = "org.jetbrains.plugins.vue"

@ApiStatus.Internal
enum class VuePluginState {
  LOADED,
  DISABLED,
  ABSENT,
}

@ApiStatus.Internal
class VuePluginEditorNotificationProvider : EditorNotificationProvider, DumbAware {
  override fun collectNotificationData(project: Project, file: VirtualFile): Function<in FileEditor, out JComponent?>? {
    val pluginId = PluginId.getId(VUE_PLUGIN_ID)
    val pluginState = when {
      PluginManagerCore.isLoaded(pluginId) -> VuePluginState.LOADED
      PluginManagerCore.getPlugin(pluginId) == null -> VuePluginState.ABSENT
      else -> VuePluginState.DISABLED
    }
    return collectNotificationData(project, file, pluginState)
  }

  fun collectNotificationData(
    project: Project,
    file: VirtualFile,
    pluginState: VuePluginState,
  ): Function<in FileEditor, out JComponent?>? {
    if (file.fileType !== VueFileType || pluginState == VuePluginState.LOADED) return null

    val pluginId = PluginId.getId(VUE_PLUGIN_ID)
    val pluginDescriptor = PluginManagerCore.getPlugin(pluginId)
    return Function { fileEditor ->
      if (fileEditor.getUserData(CLOSED) == true) return@Function null

      EditorNotificationPanel(fileEditor, EditorNotificationPanel.Status.Info).apply {
        text = VueBundle.message("vue.plugin.notification.text")
        when (pluginState) {
          VuePluginState.LOADED -> Unit
          VuePluginState.DISABLED -> {
            if (pluginDescriptor != null) {
              createActionLabel(VueBundle.message("vue.plugin.notification.enable")) {
                PluginManagerConfigurable.showPluginConfigurableAndEnable(project, setOf(pluginDescriptor))
              }
            }
          }
          VuePluginState.ABSENT -> {
            createActionLabel(VueBundle.message("vue.plugin.notification.install")) {
              installAndEnable(project, setOf(pluginId)) {
                EditorNotifications.getInstance(project).updateAllNotifications()
              }
            }
          }
        }
        setCloseAction {
          fileEditor.putUserData(CLOSED, true)
          EditorNotifications.getInstance(project).updateNotifications(file)
        }
      }
    }
  }

  private companion object {
    val CLOSED: Key<Boolean> = Key.create("vue.plugin.notification.closed")
  }
}