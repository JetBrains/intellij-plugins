// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.generation;

import org.jetbrains.annotations.NotNull;

/**
 * Replaces {@link JavaScriptGenerateGetAccessorAction} to offer a change event for a bindable ActionScript property.
 */
public final class ActionScriptGenerateGetAccessorAction extends JavaScriptGenerateGetAccessorAction {
  @Override
  protected @NotNull BaseJSGenerateHandler getGenerateHandler() {
    return new ActionScriptGenerateAccessorHandler(JSGetterSetterGenerationMode.Getter);
  }
}
