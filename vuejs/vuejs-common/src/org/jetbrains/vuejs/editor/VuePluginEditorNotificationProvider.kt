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

private const val JAVASCRIPT_PLUGIN_ID: String = "JavaScript"

/**
 * Offers the full Vue plugin for a Vue file, see [VuePluginState].
 *
 * The notification offers the install in [VuePluginState.ABSENT] and the enable in [VuePluginState.DISABLED].
 * It does not show in [VuePluginState.WAITING_FOR_UPGRADE] and [VuePluginState.FULL].
 * It does not show while the `JavaScript` plugin is not installed, because the `javascript` technology offers that plugin first.
 */
@ApiStatus.Internal
class VuePluginEditorNotificationProvider : EditorNotificationProvider, DumbAware {
  override fun collectNotificationData(project: Project, file: VirtualFile): Function<in FileEditor, out JComponent?>? {
    if (file.fileType !== VueFileType) return null
    if (PluginManagerCore.getPlugin(PluginId.getId(JAVASCRIPT_PLUGIN_ID)) == null) return null

    val pluginState = vuePluginState()
    when (pluginState) {
      VuePluginState.ABSENT, VuePluginState.DISABLED -> Unit
      VuePluginState.WAITING_FOR_UPGRADE, VuePluginState.FULL -> return null
    }
    val pluginId = PluginId.getId(VUE_PLUGIN_ID)
    val pluginDescriptor = PluginManagerCore.getPlugin(pluginId)
    return Function { fileEditor ->
      if (fileEditor.getUserData(CLOSED) == true) return@Function null

      EditorNotificationPanel(fileEditor, EditorNotificationPanel.Status.Info).apply {
        text = VueBundle.message("vue.plugin.notification.text")
        when (pluginState) {
          VuePluginState.ABSENT -> {
            createActionLabel(VueBundle.message("vue.plugin.notification.install")) {
              installAndEnable(project, setOf(pluginId)) {
                EditorNotifications.getInstance(project).updateAllNotifications()
              }
            }
          }
          VuePluginState.DISABLED -> {
            if (pluginDescriptor != null) {
              createActionLabel(VueBundle.message("vue.plugin.notification.enable")) {
                PluginManagerConfigurable.showPluginConfigurableAndEnable(project, setOf(pluginDescriptor))
              }
            }
          }
          VuePluginState.WAITING_FOR_UPGRADE, VuePluginState.FULL -> Unit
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
