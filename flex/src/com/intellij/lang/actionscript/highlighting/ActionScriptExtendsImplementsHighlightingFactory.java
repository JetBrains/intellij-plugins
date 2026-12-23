// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.actionscript.highlighting;

import com.intellij.codeInsight.highlighting.ChooseOneOrAllRunnable;
import com.intellij.codeInsight.highlighting.HighlightUsagesHandlerBase;
import com.intellij.codeInsight.highlighting.HighlightUsagesHandlerFactoryBase;
import com.intellij.ide.util.PsiElementRenderingInfo;
import com.intellij.lang.ASTNode;
import com.intellij.lang.javascript.JSElementType;
import com.intellij.lang.javascript.JSElementTypes;
import com.intellij.lang.javascript.JSTokenTypes;
import com.intellij.lang.javascript.JavaScriptBundle;
import com.intellij.lang.javascript.flex.ActionScriptDialectDetector;
import com.intellij.lang.javascript.flex.JSQualifiedNamedElementRenderer;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSReferenceList;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.JSInheritanceUtil;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.tree.IElementType;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.util.Consumer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Highlights the methods of an ActionScript class that override or implement a method from the list under the caret.
 */
final class ActionScriptExtendsImplementsHighlightingFactory extends HighlightUsagesHandlerFactoryBase {
  @Override
  public HighlightUsagesHandlerBase createHighlightUsagesHandler(@NotNull Editor editor, @NotNull PsiFile psiFile, @NotNull PsiElement target) {
    ASTNode node = target.getNode();
    if (node != null && ActionScriptDialectDetector.isActionScript(target)) {
      IElementType elementType = node.getElementType();
      if (elementType instanceof JSElementType) {
        if (elementType == JSTokenTypes.EXTENDS_KEYWORD || elementType == JSTokenTypes.IMPLEMENTS_KEYWORD) {
          PsiElement parent = target.getParent();
          if (parent instanceof JSReferenceList) {
            return new ActionScriptExtendsImplementsHighlightUsagesHandler(editor, psiFile, ((JSReferenceList)parent));
          }
        }
      }
    }

    return null;
  }

  private static class ActionScriptExtendsImplementsHighlightUsagesHandler extends HighlightUsagesHandlerBase<JSClass> {
    private static final PsiElementRenderingInfo<JSClass> CLASS_RENDERING_INFO = new PsiElementRenderingInfo<>() {
      @Override
      public @NotNull String getPresentableText(@NotNull JSClass element) {
        return StringUtil.notNullize(element.getName());
      }

      @Override
      public @Nullable String getContainerText(@NotNull JSClass element) {
        return JSQualifiedNamedElementRenderer.getContainerText(element);
      }
    };

    private final JSReferenceList myReferenceList;

    ActionScriptExtendsImplementsHighlightUsagesHandler(Editor editor, PsiFile file, JSReferenceList referenceList) {
      super(editor, file);
      myReferenceList = referenceList;
    }

    @Override
    public @NotNull List<JSClass> getTargets() {
      return ActionScriptResolveUtil.getReferencedClasses(myReferenceList);
    }

    @Override
    protected void selectTargets(final @NotNull List<? extends JSClass> targets, final @NotNull Consumer<? super List<? extends JSClass>> selectionConsumer) {
      new ChooseOneOrAllRunnable<JSClass>(targets, myEditor, JavaScriptBundle.message("popup.title.choose.class")) {
        @Override
        protected void selected(@NotNull List<? extends JSClass> classes) {
          selectionConsumer.consume(classes);
        }

        @Override
        protected @NotNull PsiElementRenderingInfo<JSClass> getRenderingInfo() {
          return CLASS_RENDERING_INFO;
        }
      }.run();
    }

    @Override
    public void computeUsages(@NotNull List<? extends JSClass> targets) {
      final JSClass clazz = PsiTreeUtil.getParentOfType(myReferenceList, JSClass.class);
      if (clazz != null) {
        boolean extendsList = JSElementTypes.EXTENDS_LISTS.contains(myReferenceList.getNode().getElementType());
        for(JSFunction fun:clazz.getFunctions()) {
          if (extendsList &&
              !ActionScriptResolveUtil.iterateOverrides(fun, (elements, scope, className) -> false, true)) {
            ASTNode identifier = fun.findNameIdentifier();
            myReadUsages.add(identifier == null ? fun.getFirstChild().getTextRange() : identifier.getTextRange());
          } else if (!extendsList) {
            boolean isImplemented = false;

            for(JSFunction ifun:JSInheritanceUtil.findImplementedMethods(fun)) {
              PsiElement parent = ActionScriptResolveUtil.findParent(ifun);
              if (parent instanceof JSClass && targets.contains(parent)) {
                isImplemented = true;
                break;
              }
            }
            ASTNode identifier = fun.findNameIdentifier();
            if (isImplemented) myReadUsages.add(identifier == null ? fun.getFirstChild().getTextRange() : identifier.getTextRange());
          }
        }
      }
    }
  }
}
