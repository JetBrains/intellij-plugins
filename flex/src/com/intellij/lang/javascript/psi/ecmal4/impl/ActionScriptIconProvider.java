package com.intellij.lang.javascript.psi.ecmal4.impl;

import icons.JavaScriptPsiIcons;
import org.jetbrains.annotations.NotNull;

import javax.swing.Icon;

public final class ActionScriptIconProvider extends JSIconProvider {
  public static final JSIconProvider INSTANCE = new ActionScriptIconProvider();

  @Override
  public @NotNull Icon getClassIcon() {
    return JavaScriptPsiIcons.Classes.ActionScriptClass;
  }

  @Override
  public @NotNull Icon getInterfaceIcon() {
    return JavaScriptPsiIcons.Classes.ActionScriptInterface;
  }
}
