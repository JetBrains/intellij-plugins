package com.intellij.lang.javascript.formatter;

import com.intellij.lang.Language;
import com.intellij.lang.javascript.flex.FlexSupportLoader;
import com.intellij.psi.codeStyle.CodeStyleSettings;
import org.jetbrains.annotations.NotNull;

/**
 * Just a placeholder for ECMA4 (aka ActionScript) settings, shares all the options with JSCodeStyleSettings.
 *
 * @author Rustam Vishnyakov
 */
public class ECMA4CodeStyleSettings extends JSCodeStyleSettings {

  @Override
  protected @NotNull Language getLanguage() {
    return FlexSupportLoader.ECMA_SCRIPT_L4;
  }

  public ECMA4CodeStyleSettings(CodeStyleSettings container) {
    super("ECMA4CodeStyleSettings", container);
    SPACE_AFTER_TYPE_COLON = false;
  }
}
