// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.flex;

import com.intellij.lang.javascript.DialectDetector;
import com.intellij.lang.javascript.psi.JSFile;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.xml.XmlElement;
import org.jetbrains.annotations.NotNull;

/**
 * Detects the ActionScript code with the rules of Flex.
 * Unlike {@link DialectDetector#isActionScript}, it also treats an MXML or FXG file, its XML elements,
 * and a JavaScript file from a SWF or SWC library as ActionScript.
 */
public final class ActionScriptDialectDetector {
  private ActionScriptDialectDetector() {
  }

  public static boolean isActionScript(@NotNull PsiElement element) {
    if (DialectDetector.isActionScript(element)) return true;
    if (element instanceof XmlElement) {
      PsiFile file = element.getContainingFile();
      return file != null && FlexSupportLoader.isMxmlOrFxgFile(file);
    }
    if (element instanceof JSFile file) {
      VirtualFile virtualFile = file.getOriginalFile().getVirtualFile();
      return virtualFile != null &&
             ("swf".equalsIgnoreCase(virtualFile.getExtension()) || "swc".equalsIgnoreCase(virtualFile.getExtension()));
    }
    return false;
  }
}
