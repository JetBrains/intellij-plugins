// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.flex;

import com.intellij.lang.javascript.dialects.JSDialectSpecificHandlersFactory;
import com.intellij.lang.javascript.findUsages.JSQualifiedNameProvider;
import com.intellij.lang.javascript.psi.JSLiteralExpression;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSQualifiedNamedElement;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.JSClassResolver;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.lang.javascript.psi.resolve.ResolveResultSink;
import com.intellij.lang.javascript.psi.resolve.SinkResolveProcessor;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.editor.EditorModificationUtil;
import com.intellij.openapi.project.DumbService;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiComment;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.ResolveState;
import com.intellij.psi.impl.source.tree.injected.InjectedLanguageUtil;
import com.intellij.psi.search.GlobalSearchScope;
import com.intellij.psi.util.PsiTreeUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Finds an ActionScript element by its qualified name.
 * A paste of the reference into ActionScript code adds an import and uses the short name.
 */
public final class ActionScriptQualifiedNameProvider extends JSQualifiedNameProvider {
  @Override
  public PsiElement qualifiedNameToElement(@NotNull String fqn, @NotNull Project project) {
    if (DumbService.isDumb(project)) return null;
    GlobalSearchScope searchScope = GlobalSearchScope.allScope(project);
    JSClassResolver resolver = JSDialectSpecificHandlersFactory.forLanguage(FlexSupportLoader.ECMA_SCRIPT_L4).getClassResolver();
    PsiElement element = resolver.findClassByQName(fqn, searchScope);
    if (element != null) return element;

    int i = fqn.lastIndexOf('.');
    if (i == -1) return null;
    PsiElement parent = resolver.findClassByQName(fqn.substring(0, i), searchScope);
    if (!(parent instanceof JSClass)) return null;
    String name = fqn.substring(i + 1);
    SinkResolveProcessor<ResolveResultSink> processor = new SinkResolveProcessor<>(name, parent, new ResolveResultSink(parent, name));
    parent.processDeclarations(processor, ResolveState.initial(), parent, parent);
    return processor.getResult();
  }

  @Override
  public void insertQualifiedName(@NotNull String fqn, @NotNull PsiElement element, @NotNull Editor editor, @NotNull Project project) {
    PsiFile file = PsiDocumentManager.getInstance(project).getPsiFile(editor.getDocument());
    String shortName = fqn.substring(fqn.lastIndexOf('.') + 1);
    boolean useShortName = false;
    boolean doQualify = element instanceof JSQualifiedNamedElement &&
                        !shortName.equals(fqn) &&
                        !(JSResolveUtil.findParent(element) instanceof JSClass);
    boolean adequatePlace = false;

    if (doQualify && file != null) {
      PsiElement context = InjectedLanguageUtil.findElementAtNoCommit(file, editor.getCaretModel().getOffset());
      adequatePlace = canQualifyInContext(context);
      if (adequatePlace && !ActionScriptResolveUtil.shortReferenceIsAmbiguousOrUnequal(shortName, context, fqn, true)) {
        useShortName = true;
      }
    }

    EditorModificationUtil.insertStringAtCaret(editor, useShortName ? shortName : fqn);

    if (doQualify && adequatePlace) {
      PsiDocumentManager.getInstance(project).commitDocument(editor.getDocument());

      PsiElement at = InjectedLanguageUtil.findElementAtNoCommit(file, editor.getCaretModel().getOffset() - 1);
      JSReferenceExpression expr = PsiTreeUtil.getParentOfType(at, JSReferenceExpression.class);
      if (expr != null) {
        ImportUtils.doImport(expr, fqn, true);
      }
    }
  }

  private static boolean canQualifyInContext(@Nullable PsiElement context) {
    if (context == null) return false;
    PsiElement parent = context.getParent();
    return !(parent instanceof JSLiteralExpression) &&
           !(parent instanceof PsiComment) &&
           parent.getContainingFile().getLanguage().isKindOf(FlexSupportLoader.ECMA_SCRIPT_L4);
  }
}
