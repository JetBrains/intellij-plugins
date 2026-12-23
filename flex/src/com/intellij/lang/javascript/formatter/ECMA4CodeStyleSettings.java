package com.intellij.lang.javascript.formatter;

import com.intellij.lang.Language;
import com.intellij.lang.javascript.flex.FlexSupportLoader;
import com.intellij.psi.codeStyle.CodeStyleSettings;
import org.jetbrains.annotations.NotNull;

/**
 * The ECMA4 (aka ActionScript) settings. They share all the options with JSCodeStyleSettings and add the indent of the package children.
 *
 * @author Rustam Vishnyakov
 */
public class ECMA4CodeStyleSettings extends JSCodeStyleSettings {
  public int INDENT_PACKAGE_CHILDREN = DO_NOT_INDENT;

  @Override
  protected @NotNull Language getLanguage() {
    return FlexSupportLoader.ECMA_SCRIPT_L4;
  }

  public ECMA4CodeStyleSettings(CodeStyleSettings container) {
    super("ECMA4CodeStyleSettings", container);
    SPACE_AFTER_TYPE_COLON = false;
  }
}
