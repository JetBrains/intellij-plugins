// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.generation;

import org.jetbrains.annotations.NotNull;

/**
 * Replaces {@link JavaScriptGenerateSetAccessorAction} to offer a change event for a bindable ActionScript property.
 */
public final class ActionScriptGenerateSetAccessorAction extends JavaScriptGenerateSetAccessorAction {
  @Override
  protected @NotNull BaseJSGenerateHandler getGenerateHandler() {
    return new ActionScriptGenerateAccessorHandler(JSGetterSetterGenerationMode.Setter);
  }
}
