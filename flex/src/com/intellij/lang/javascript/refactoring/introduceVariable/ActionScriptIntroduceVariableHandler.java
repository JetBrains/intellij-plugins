// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.refactoring.introduceVariable;

import com.intellij.lang.javascript.JSLanguageDialect;
import com.intellij.lang.javascript.JavaScriptBundle;
import com.intellij.lang.javascript.names.JSNameSuggestionsUtil;
import com.intellij.lang.javascript.psi.JSBinaryExpression;
import com.intellij.lang.javascript.psi.JSElement;
import com.intellij.lang.javascript.psi.JSEmbeddedContent;
import com.intellij.lang.javascript.psi.JSExpression;
import com.intellij.lang.javascript.psi.JSNewExpression;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.JSSourceElement;
import com.intellij.lang.javascript.psi.JSThrowExpression;
import com.intellij.lang.javascript.psi.JSVarStatement;
import com.intellij.lang.javascript.psi.ecmal4.JSGenericSignature;
import com.intellij.lang.javascript.psi.impl.JSPsiElementFactory;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.lang.javascript.psi.types.primitives.JSVoidType;
import com.intellij.lang.javascript.psi.util.JSParenthesesUtils;
import com.intellij.lang.javascript.refactoring.introduce.ActionScriptIntroduceUtil;
import com.intellij.lang.javascript.refactoring.introduce.BaseIntroduceSettings;
import com.intellij.lang.javascript.refactoring.introduce.JSBaseInplaceIntroducer;
import com.intellij.lang.javascript.refactoring.introduce.JSIntroducedExpressionUtil;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Pair;
import com.intellij.openapi.util.Pass;
import com.intellij.openapi.util.TextRange;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiErrorElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.SyntaxTraverser;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.refactoring.IntroduceTargetChooser;
import com.intellij.refactoring.introduce.inplace.OccurrencesChooser;
import com.intellij.util.ArrayUtil;
import com.intellij.util.IncorrectOperationException;
import com.intellij.util.containers.ContainerUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;

/**
 * The Introduce Variable handler of ActionScript.
 * It adds the type of the variable, imports the type, and finds the anchor of the declaration by the ActionScript rules.
 */
public class ActionScriptIntroduceVariableHandler extends JSIntroduceVariableHandler {
  private static final String PLACEHOLDER = "_foobar_";

  /**
   * Shows the platform chooser of the expression also in a test, so that a test can intercept it as a popup.
   */
  public ActionScriptIntroduceVariableHandler() {
    super((editor, expressions, callback, renderer) -> IntroduceTargetChooser.<JSExpression>showChooser(editor, expressions, new Pass<>() {
      @Override
      public void pass(JSExpression expression) {
        callback.accept(expression);
      }
    }, renderer));
  }

  @Override
  protected @NotNull JSBaseInplaceIntroducer<BaseIntroduceSettings> createIntroducer(BaseIntroduceContext<BaseIntroduceSettings> context,
                                                                                     PsiElement scope,
                                                                                     Editor editor,
                                                                                     Project project,
                                                                                     JSExpression[] occurrences,
                                                                                     Runnable callback) {
    return new ActionScriptVariableInplaceIntroducer(project, editor, occurrences, this, context, callback);
  }

  @Override
  protected @Nullable List<Pair<JSExpression, TextRange>> getCandidateExpressions(@Nullable Editor editor,
                                                                                  @NotNull PsiFile file,
                                                                                  int start,
                                                                                  int end) {
    List<Pair<JSExpression, TextRange>> candidates = super.getCandidateExpressions(editor, file, start, end);
    if (candidates == null || candidates.isEmpty()) return candidates;
    if (ActionScriptResolveUtil.isInsideAnonymousEventHandler(candidates.get(0).first)) {
      return null;
    }
    List<Pair<JSExpression, TextRange>> validCandidates = ContainerUtil.filter(candidates, candidate -> !ActionScriptIntroduceUtil.isInvalidReference(candidate.first));
    if (validCandidates.isEmpty() && start == end) {
      validCandidates = getCandidatesAfterTypeSignature(editor, file, candidates);
    }
    candidates = validCandidates;
    if (candidates.isEmpty()) {
      showDefaultErrorHint(editor, file);
      return null;
    }
    return candidates;
  }

  /**
   * Gets the candidates that enclose the generic signature of the last candidate, such as {@code new <String>[]} for {@code String}.
   * The search at the caret stops at the signature when it found a type reference in it.
   */
  private @NotNull List<Pair<JSExpression, TextRange>> getCandidatesAfterTypeSignature(@Nullable Editor editor,
                                                                                       @NotNull PsiFile file,
                                                                                       @NotNull List<Pair<JSExpression, TextRange>> candidates) {
    PsiElement signature = ContainerUtil.getLastItem(candidates).first.getParent();
    if (!(signature instanceof JSGenericSignature)) return List.of();
    int offset = signature.getTextRange().getEndOffset();
    List<Pair<JSExpression, TextRange>> enclosing = super.getCandidateExpressions(editor, file, offset, offset);
    if (enclosing == null) return List.of();
    return ContainerUtil.filter(enclosing, candidate -> !ActionScriptIntroduceUtil.isInvalidReference(candidate.first) &&
                                                        PsiTreeUtil.isAncestor(candidate.first, signature, true));
  }

  /**
   * Suggests first the plural name of the element type for a new generic object, such as {@code ints} for {@code new Vector.<int>()}.
   */
  @Override
  protected InplaceSettings<BaseIntroduceSettings> getInplaceSettings(Pair<JSExpression, TextRange> expr,
                                                                      JSExpression[] occurrences,
                                                                      PsiElement scope,
                                                                      OccurrencesChooser.ReplaceChoice choice) {
    InplaceSettings<BaseIntroduceSettings> inplaceSettings = super.getInplaceSettings(expr, occurrences, scope, choice);
    String genericName = suggestNameForNewGenericObject(expr.first, scope);
    if (genericName == null) return inplaceSettings;

    String[] names = ArrayUtil.prepend(genericName, ArrayUtil.remove(inplaceSettings.getSuggestedNames(), genericName));
    Settings settings = (Settings)inplaceSettings.getSettings();
    return new InplaceSettings<>() {
      @Override
      public String[] getSuggestedNames() {
        return names;
      }

      @Override
      public BaseIntroduceSettings getSettings() {
        return new Settings() {
          @Override
          public IntroducedVarType getIntroducedVarType() {
            return settings.getIntroducedVarType();
          }

          @Override
          public boolean isReplaceAllOccurrences() {
            return settings.isReplaceAllOccurrences();
          }

          @Override
          public String getVariableName() {
            return genericName;
          }

          @Override
          public String getVariableType() {
            return settings.getVariableType();
          }
        };
      }
    };
  }

  private static @Nullable String suggestNameForNewGenericObject(@NotNull JSExpression expression, @Nullable PsiElement scope) {
    if (!(expression instanceof JSNewExpression newExpression)) return null;
    JSGenericSignature signature = PsiTreeUtil.getChildOfType(newExpression.getMethodExpression(), JSGenericSignature.class);
    JSReferenceExpression typeReference = signature != null ? signature.getTypeReference() : null;
    String typeName = typeReference != null ? typeReference.getReferenceName() : null;
    if (StringUtil.isEmpty(typeName)) return null;
    String name = StringUtil.decapitalize(StringUtil.pluralize(typeName));
    return scope != null ? JSNameSuggestionsUtil.ensureUniqueVariableName(name, scope, new HashSet<>(), false) : name;
  }

  /**
   * Does the checks of the base handler.
   * The JavaScript checks of an embedded fragment and of {@code this} do not apply to ActionScript.
   */
  @Override
  protected boolean validateSelectedExpression(@NotNull PsiFile file,
                                               @Nullable Editor editor,
                                               @NotNull Pair<JSExpression, TextRange> expressionDescriptor) {
    JSExpression expression = expressionDescriptor.first;
    if (JSResolveUtil.getExpressionJSType(expression) instanceof JSVoidType) {
      showErrorHint(editor, file, JavaScriptBundle.message(getCannotIntroduceVoidExpressionTypeMessagePropertyKey()));
      return false;
    }
    if (SyntaxTraverser.psiTraverser(expression).filter(JSThrowExpression.class).isNotEmpty()) {
      showErrorHint(editor, file, JavaScriptBundle.message("javascript.introduce.throw.expressions.unsupported"));
      return false;
    }
    if (expression instanceof JSBinaryExpression &&
        JSIntroducedExpressionUtil.willReplacePartOfExpression(expressionDescriptor) &&
        expressionDescriptor.second != null) {
      TextRange range = expressionDescriptor.second.shiftLeft(expression.getTextOffset());
      String introducedExpressionText = range.substring(expression.getText());
      String expressionTextBefore = expression.getText().substring(0, range.getStartOffset());
      String expressionTextAfter = expression.getText().substring(range.getEndOffset());
      JSExpression firstExpression =
        JSPsiElementFactory.createJSExpression(expressionTextBefore + PLACEHOLDER + expressionTextAfter, expression);
      JSExpression secondExpression = JSPsiElementFactory.createJSExpression(introducedExpressionText, expression);
      if (hasSyntaxErrors(firstExpression) || hasSyntaxErrors(secondExpression)) {
        showErrorHint(editor, file, JavaScriptBundle.message(getCannotIntroduceMessagePropertyKey()));
        return false;
      }
      JSReferenceExpression placeholder = SyntaxTraverser.psiTraverser(firstExpression).filter(JSReferenceExpression.class)
        .filter(r -> PLACEHOLDER.equals(r.getReferenceName())).first();
      if (placeholder == null || JSParenthesesUtils.needsParenthesis(placeholder, secondExpression, true)) {
        showErrorHint(editor, file, JavaScriptBundle.message("javascript.introduce.breaks.operator.precedence"));
        return false;
      }
    }
    PsiElement expressionParent = expression.getParent();
    if (expressionParent instanceof JSEmbeddedContent && expressionParent.getParent() == expression.getContainingFile()) {
      showErrorHint(editor, file, JavaScriptBundle.message("javascript.introduce.in.embedded.expression"));
      return false;
    }
    return true;
  }

  private static boolean hasSyntaxErrors(@NotNull JSExpression expression) {
    return SyntaxTraverser.psiTraverser(expression).filter(PsiErrorElement.class).isNotEmpty();
  }

  @Override
  protected JSElement getElementForContextTypeCheck(BaseIntroduceContext<BaseIntroduceSettings> baseIntroduceContext,
                                                    JSSourceElement anchor) {
    return baseIntroduceContext.expressionDescriptor.first;
  }

  @Override
  protected boolean shouldAddTypeAnnotation(JSExpression expression, BaseIntroduceSettings settings) {
    return true;
  }

  /**
   * Replaces the type of the declaration with the ActionScript type, and imports that type.
   */
  @Override
  protected Pair<JSVarStatement, Boolean> prepareDeclaration(String varDeclText,
                                                             BaseIntroduceContext<BaseIntroduceSettings> introduceContext,
                                                             Project project,
                                                             @Nullable JSLanguageDialect languageDialect,
                                                             JSSourceElement sourceElement,
                                                             Editor editor) throws IncorrectOperationException {
    String declarationStart = getDeclText(introduceContext, sourceElement);
    if (varDeclText.equals(declarationStart) || varDeclText.startsWith(declarationStart + ":")) {
      String type = ActionScriptIntroduceUtil.evaluateType(introduceContext.expressionDescriptor, introduceContext.settings.getVariableType());
      varDeclText = type == null ? declarationStart : declarationStart + ":" + type;
    }
    return super.prepareDeclaration(varDeclText, introduceContext, project, languageDialect, sourceElement, editor);
  }

  @Override
  protected JSSourceElement findAnchor(BaseIntroduceContext<BaseIntroduceSettings> context, boolean replaceAllOccurrences) {
    JSExpression expression = context.expressionDescriptor.first;
    return ActionScriptIntroduceUtil.getAnchorToInsert(replaceAllOccurrences ? context.occurrences : new JSExpression[]{expression});
  }
}
