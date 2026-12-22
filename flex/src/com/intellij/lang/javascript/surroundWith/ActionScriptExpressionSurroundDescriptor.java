// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.surroundWith;

import com.intellij.lang.surroundWith.Surrounder;
import org.jetbrains.annotations.NotNull;

/**
 * Surrounds an ActionScript expression with a cast.
 * The JavaScript descriptor gives the other expression surrounders.
 */
public final class ActionScriptExpressionSurroundDescriptor extends JSExpressionSurroundDescriptor {
  private static final Surrounder[] SURROUNDERS = {new JSWithCastSurrounder()};

  @Override
  public Surrounder @NotNull [] getSurrounders() {
    return SURROUNDERS;
  }
}
