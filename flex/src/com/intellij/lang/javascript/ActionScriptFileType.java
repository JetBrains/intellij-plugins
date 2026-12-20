package com.intellij.lang.javascript;

import com.intellij.icons.AllIcons;
import com.intellij.lang.javascript.flex.FlexSupportLoader;
import com.intellij.openapi.fileTypes.LanguageFileType;
import org.jetbrains.annotations.NotNull;

import javax.swing.Icon;

public final class ActionScriptFileType extends LanguageFileType {
  public static final LanguageFileType INSTANCE = new ActionScriptFileType();

  private ActionScriptFileType() {
    super(FlexSupportLoader.ECMA_SCRIPT_L4);
  }

  @Override
  public @NotNull String getName() {
    return "ActionScript";
  }

  @Override
  public @NotNull String getDescription() {
    return JavaScriptBundle.message("filetype.actionscript.description");
  }

  @Override
  public @NotNull String getDefaultExtension() {
    return "as";
  }

  @Override
  public Icon getIcon() {
    return AllIcons.FileTypes.AS;
  }
}
