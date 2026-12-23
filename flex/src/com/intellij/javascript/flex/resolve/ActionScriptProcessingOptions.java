// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.javascript.flex.resolve;

import com.intellij.lang.javascript.psi.resolve.ResolveProcessor;

public abstract class ActionScriptProcessingOptions extends ResolveProcessor.ProcessingOptions {
  /**
   * Returns {@code true} when the resolve looks for packages and not for the elements in them.
   */
  public abstract boolean needPackages();
}
