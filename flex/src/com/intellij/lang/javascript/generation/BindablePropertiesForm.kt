package com.intellij.lang.javascript.generation

import com.intellij.application.options.CodeStyle
import com.intellij.lang.javascript.flex.FlexBundle
import com.intellij.lang.javascript.formatter.ECMA4CodeStyleSettings
import com.intellij.lang.javascript.formatter.JSCodeStyleSettings
import com.intellij.lang.javascript.formatter.JSFormatterUtil
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.text.StringUtil
import com.intellij.openapi.wm.IdeFocusManager
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBTextField
import com.intellij.ui.dsl.builder.AlignX
import com.intellij.ui.dsl.builder.panel
import com.intellij.ui.layout.selected
import javax.swing.JPanel
import javax.swing.JTextField

private const val PROPERTY_PLACEHOLDER = "{property}"
private const val PROPERTY_UPPERCASE_PLACEHOLDER = "{PROPERTY}"

private fun constructEventName(property: String): String = property + "Changed"

private fun constructEventConstantName(property: String): String = property + "_CHANGED_EVENT"

private fun replaceTokens(s: String, parameterName: String): String =
  s.replace(PROPERTY_PLACEHOLDER, parameterName)
    .replace(PROPERTY_UPPERCASE_PLACEHOLDER, StringUtil.toUpperCase(parameterName))

internal class BindablePropertiesForm(private val project: Project, suggestEventConstant: Boolean) : EventBinder {
  private lateinit var bindEventCheckBox: JBCheckBox
  private lateinit var eventConstantCheckBox: JBCheckBox
  private lateinit var eventConstantTextField: JTextField
  private lateinit var eventTextField: JBTextField
  private val codeStyleSettings: JSCodeStyleSettings = CodeStyle.getSettings(project).getCustomSettings(ECMA4CodeStyleSettings::class.java)

  private val mainPanel = panel {
    row {
      checkBox(FlexBundle.message("generation.bindable.event"))
        .applyToComponent { bindEventCheckBox = this }
      textField()
        .align(AlignX.FILL)
        .enabledIf(bindEventCheckBox.selected)
        .applyToComponent { eventTextField = this }
    }
    row {
      checkBox(FlexBundle.message("generation.event.constant"))
        .applyToComponent { eventConstantCheckBox = this }
      textField()
        .align(AlignX.FILL)
        .enabledIf(eventConstantCheckBox.selected)
        .applyToComponent { eventConstantTextField = this }
    }
      .visible(suggestEventConstant)
      .enabledIf(bindEventCheckBox.selected)
  }

  init {
    eventTextField.text = constructEventName(PROPERTY_PLACEHOLDER)
    eventConstantTextField.text = constructEventConstantName(PROPERTY_UPPERCASE_PLACEHOLDER)

    bindEventCheckBox.addActionListener {
      if (eventTextField.isEnabled) {
        IdeFocusManager.getInstance(project).requestFocus(eventTextField, true)
      }
    }

    eventConstantCheckBox.addActionListener {
      if (eventConstantTextField.isEnabled) {
        IdeFocusManager.getInstance(project).requestFocus(eventConstantTextField, true)
      }
    }
  }

  fun getMainPanel(): JPanel = mainPanel

  override fun isBindEvent(): Boolean = bindEventCheckBox.isSelected

  override fun getEventName(parameterName: String): String =
    replaceTokens(
      eventTextField.text.trim(),
      JSFormatterUtil.transformVarNameToAccessorName(parameterName, codeStyleSettings) ?: parameterName
    )

  override fun isCreateEventConstant(): Boolean = eventConstantCheckBox.isSelected

  override fun getEventConstantName(parameterName: String): String =
    replaceTokens(
      eventConstantTextField.text.trim(),
      JSFormatterUtil.transformVarNameToAccessorName(parameterName, codeStyleSettings) ?: parameterName
    )
}