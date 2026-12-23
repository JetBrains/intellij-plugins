package com.intellij.javascript.flex;

import com.intellij.javascript.flex.css.FlexCssSupport;
import com.intellij.javascript.flex.css.FlexCssUtil;
import com.intellij.lang.ASTNode;
import com.intellij.lang.javascript.JSKeywordSets;
import com.intellij.lang.javascript.flex.FlexModuleType;
import com.intellij.lang.javascript.psi.JSArgumentList;
import com.intellij.lang.javascript.psi.JSAssignmentExpression;
import com.intellij.lang.javascript.psi.JSCallExpression;
import com.intellij.lang.javascript.psi.JSDefinitionExpression;
import com.intellij.lang.javascript.psi.JSExpression;
import com.intellij.lang.javascript.psi.JSLiteralExpression;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.ecmal4.JSAttribute;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeNameValuePair;
import com.intellij.lang.javascript.psi.ecmal4.impl.ActionScriptReferenceSet;
import com.intellij.lang.javascript.psi.ecmal4.impl.JSAttributeImpl;
import com.intellij.lang.javascript.psi.impl.JSLiteralExpressionImpl;
import com.intellij.lang.javascript.psi.jsdoc.JSDocTagNamepath;
import com.intellij.lang.javascript.psi.jsdoc.JSDocTagType;
import com.intellij.openapi.module.Module;
import com.intellij.openapi.module.ModuleType;
import com.intellij.openapi.util.TextRange;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiReference;
import com.intellij.psi.PsiReferenceContributor;
import com.intellij.psi.PsiReferenceProvider;
import com.intellij.psi.PsiReferenceRegistrar;
import com.intellij.psi.filters.ElementFilter;
import com.intellij.psi.filters.position.FilterPattern;
import com.intellij.util.ProcessingContext;
import org.jetbrains.annotations.NotNull;

import static com.intellij.openapi.module.ModuleUtilCore.findModuleForPsiElement;
import static com.intellij.patterns.PlatformPatterns.psiElement;

public final class ActionScriptReferenceContributor extends PsiReferenceContributor {

  public static final String SET_STYLE_METHOD_NAME = "setStyle";

  @Override
  public void registerReferenceProviders(final @NotNull PsiReferenceRegistrar registrar) {
    registrar.registerReferenceProvider(psiElement(JSAttribute.class), new JSAttributeReferenceProvider(),
                                        PsiReferenceRegistrar.LOWER_PRIORITY);

    registrar.registerReferenceProvider(psiElement(JSLiteralExpression.class).and(new FilterPattern(new ElementFilter() {
      @Override
      public boolean isAcceptable(Object element, PsiElement context) {
        PsiElement parent = ((JSLiteralExpression)element).getParent();
        if (parent instanceof JSArgumentList) {
          JSExpression[] arguments = ((JSArgumentList)parent).getArguments();
          if (arguments.length > 0 && arguments[0] == element) {
            parent = parent.getParent();
            if (parent instanceof JSCallExpression) {
              JSExpression invokedMethod = ((JSCallExpression)parent).getMethodExpression();
              if (invokedMethod instanceof JSReferenceExpression) {
                String methodName = ((JSReferenceExpression)invokedMethod).getReferencedName();
                if (SET_STYLE_METHOD_NAME.equals(methodName)) {
                  Module module = findModuleForPsiElement(parent);
                  return module != null && ModuleType.get(module) == FlexModuleType.getInstance();
                }
              }
            }
          }
        }
        return false;
      }

      @Override
      public boolean isClassAcceptable(Class hintClass) {
        return true;
      }
    })), new PsiReferenceProvider() {
      @Override
      public PsiReference @NotNull [] getReferencesByElement(@NotNull PsiElement element, @NotNull ProcessingContext context) {
        FlexCssSupport cssSupport = FlexCssSupport.getInstance();
        String value = element.getText();
        if (cssSupport != null && FlexCssUtil.inQuotes(value)) {
          return new PsiReference[]{cssSupport.createCssPropertyValueReference(element)};
        }
        return PsiReference.EMPTY_ARRAY;
      }
    });

    registrar.registerReferenceProvider(psiElement(JSLiteralExpression.class).and(new FilterPattern(new ElementFilter() {
      @Override
      public boolean isAcceptable(Object element, PsiElement context) {
        PsiElement parent = ((JSLiteralExpression)element).getParent();
        if (parent instanceof JSAssignmentExpression) {
          PsiElement assignee = parent.getChildren()[0];
          if (assignee instanceof JSDefinitionExpression) {
            JSExpression expression = ((JSDefinitionExpression)assignee).getExpression();
            if (expression instanceof JSReferenceExpression) {
              String refName = ((JSReferenceExpression)expression).getReferencedName();
              if (refName != null && FlexCssUtil.isStyleNameProperty(refName)) {
                Module module = findModuleForPsiElement(parent);
                return module != null && ModuleType.get(module) == FlexModuleType.getInstance();
              }
            }
          }
        }
        return false;
      }

      @Override
      public boolean isClassAcceptable(Class hintClass) {
        return true;
      }
    })), new PsiReferenceProvider() {
      @Override
      public PsiReference @NotNull [] getReferencesByElement(@NotNull PsiElement element, @NotNull ProcessingContext context) {
        FlexCssSupport cssSupport = FlexCssSupport.getInstance();
        String value = element.getText();
        if (cssSupport != null && FlexCssUtil.inQuotes(value)) {
          return new PsiReference[]{cssSupport.createCssClassValueReference(element)};
        }
        return PsiReference.EMPTY_ARRAY;
      }
    });

    registrar.registerReferenceProvider(psiElement(JSLiteralExpression.class).and(new FilterPattern(new ElementFilter() {
      @Override
      public boolean isAcceptable(Object element, PsiElement context) {
        PsiElement parent = ((JSLiteralExpression)element).getParent();
        if (parent instanceof JSArgumentList) {
          final JSExpression[] arguments = ((JSArgumentList)parent).getArguments();
          if (arguments.length > 0 && arguments[0] == element) {
            parent = parent.getParent();
            if (parent instanceof JSCallExpression) {
              final JSExpression invokedMethod = ((JSCallExpression)parent).getMethodExpression();
              if (invokedMethod instanceof JSReferenceExpression) {
                final String methodName = ((JSReferenceExpression)invokedMethod).getReferencedName();
                if (methodName != null && FlexCssUtil.isStyleNameMethod(methodName)) {
                  Module module = findModuleForPsiElement(parent);
                  return module != null && ModuleType.get(module) == FlexModuleType.getInstance();
                }
              }
            }
          }
        }
        return false;
      }

      @Override
      public boolean isClassAcceptable(Class hintClass) {
        return true;
      }
    })), new PsiReferenceProvider() {
      @Override
      public PsiReference @NotNull [] getReferencesByElement(@NotNull PsiElement element, @NotNull ProcessingContext context) {
        FlexCssSupport cssSupport = FlexCssSupport.getInstance();
        String value = element.getText();
        if (cssSupport != null && FlexCssUtil.inQuotes(value)) {
          return new PsiReference[]{cssSupport.createCssClassValueReference(element)};
        }
        return PsiReference.EMPTY_ARRAY;
      }
    });

    registrar.registerReferenceProvider(psiElement(JSLiteralExpression.class), new FlexPropertyReferenceProvider());
    // the references of a string literal when no other provider gives a reference
    registrar.registerReferenceProvider(psiElement(JSLiteralExpression.class), new PsiReferenceProvider() {
      @Override
      public PsiReference @NotNull [] getReferencesByElement(@NotNull PsiElement element, @NotNull ProcessingContext context) {
        JSLiteralExpression literal = (JSLiteralExpression)element;
        if (!literal.isQuotedLiteral() || literal.getTextLength() >= JSLiteralExpressionImpl.MAX_LITERAL_PROCESSING_SIZE) {
          return PsiReference.EMPTY_ARRAY;
        }
        ActionScriptReferenceSet referenceSet = new ActionScriptReferenceSet(literal, true);
        referenceSet.update(literal.getText(), 0);
        return referenceSet.getReferences();
      }
    }, PsiReferenceRegistrar.LOWER_PRIORITY);
    registrar.registerReferenceProvider(psiElement(JSAttributeNameValuePair.class), new FlexAttributeReferenceProvider());
    ActionScriptDocReferenceProvider docReferenceProvider = new ActionScriptDocReferenceProvider();
    registrar.registerReferenceProvider(psiElement(JSDocTagNamepath.class), docReferenceProvider);
    registrar.registerReferenceProvider(psiElement(JSDocTagType.class), docReferenceProvider);
  }

  private static class JSAttributeReferenceProvider extends PsiReferenceProvider {
    @Override
    public boolean acceptsTarget(@NotNull PsiElement target) {
      return target instanceof JSAttribute;
    }

    @Override
    public PsiReference @NotNull [] getReferencesByElement(@NotNull PsiElement element, @NotNull ProcessingContext context) {
      final ASTNode node = element.getNode().findChildByType(JSKeywordSets.IDENTIFIER_TOKENS_SET);
      if (node != null) {
        final int startOffsetInParent = node.getPsi().getStartOffsetInParent();
        final TextRange range = new TextRange(startOffsetInParent, startOffsetInParent + node.getTextLength());

        return new PsiReference[]{new JSAttributeImpl.AttrNameReference((JSAttribute)element, range)};
      }
      return PsiReference.EMPTY_ARRAY;
    }
  }
}
