// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.validation.fixes;

import com.intellij.lang.javascript.flex.ECMAScriptImportOptimizer;
import com.intellij.lang.javascript.flex.ImportUtils;
import com.intellij.lang.javascript.psi.ecmal4.XmlBackedJSClass;
import com.intellij.lang.javascript.refactoring.FormatFixer;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Adds a supertype to an ActionScript class and imports the supertype.
 */
public final class ActionScriptCreateInheritanceFix extends CreateInheritanceFix {
  private final String mySupertypeQname;

  public ActionScriptCreateInheritanceFix(@Nullable PsiElement element, String supertypeQname, boolean supertypeIsInterface) {
    super(element, supertypeQname, supertypeIsInterface);
    mySupertypeQname = supertypeQname;
  }

  @Override
  public void invoke(@NotNull Project project,
                     @NotNull PsiFile psiFile,
                     @Nullable Editor editor,
                     @NotNull PsiElement startElement,
                     @NotNull PsiElement endElement) {
    super.invoke(project, psiFile, editor, startElement, endElement);
    if (mySupertypeQname.contains(".") && !(startElement instanceof XmlBackedJSClass)) {
      List<FormatFixer> formatters = new ArrayList<>();
      formatters.add(ImportUtils.insertImportStatements(startElement, Collections.singletonList(mySupertypeQname)));
      formatters.addAll(ECMAScriptImportOptimizer.executeNoFormat(startElement.getContainingFile()));
      FormatFixer.fixAll(formatters);
    }
  }
}
