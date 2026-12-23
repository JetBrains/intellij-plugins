// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.formatter;

import com.intellij.formatting.Spacing;
import com.intellij.lang.ASTNode;
import com.intellij.lang.Language;
import com.intellij.lang.actionscript.ActionScriptElementTypes;
import com.intellij.lang.actionscript.ActionScriptTokenSets;
import com.intellij.lang.javascript.JSElementTypes;
import com.intellij.lang.javascript.JSTokenTypes;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSParameter;
import com.intellij.lang.javascript.psi.JSVarStatement;
import com.intellij.lang.javascript.psi.JSVariable;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSImportStatement;
import com.intellij.lang.typescript.BasicTypeScriptElementTypes;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.psi.PsiElement;
import com.intellij.psi.TokenType;
import com.intellij.psi.codeStyle.CodeStyleSettings;
import com.intellij.psi.tree.IElementType;
import com.intellij.psi.tree.TokenSet;
import com.intellij.util.ArrayUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import static com.intellij.lang.javascript.JSElementTypes.BLOCK_STATEMENTS;
import static com.intellij.lang.javascript.JSExtendedLanguagesTokenSetProvider.CLASSES;

/**
 * The spacing of the ActionScript code: packages, imports, namespaces and the AS functions.
 */
public class ActionScriptSpacingProcessor extends JSSpacingProcessor {
  private static final TokenSet NOT_A_PACKAGE_CONTENT = TokenSet.create(JSTokenTypes.PACKAGE_KEYWORD, JSElementTypes.REFERENCE_EXPRESSION,
                                                                       JSTokenTypes.LBRACE, JSTokenTypes.RBRACE);

  public ActionScriptSpacingProcessor(ASTNode parent,
                                      ASTNode child1,
                                      ASTNode child2,
                                      CodeStyleSettings topSettings,
                                      Language dialect,
                                      @NotNull JSCodeStyleSettings jsCodeStyleSettings) {
    super(parent, child1, child2, topSettings, dialect, jsCodeStyleSettings);
  }

  static boolean isPackageContent(@NotNull IElementType type) {
    return !NOT_A_PACKAGE_CONTENT.contains(type);
  }

  @Override
  public Spacing calcSpacing() {
    if (type1 == ActionScriptElementTypes.IMPORT_STATEMENT && JSFormatterUtil.isSameLineComment(myChild2)) {
      visit(myParent);
      return myResult;
    }
    if (type1 == JSTokenTypes.END_OF_LINE_COMMENT && type2 == ActionScriptElementTypes.IMPORT_STATEMENT) {
      return Spacing.createSpacing(0, 0, 1, myCommonSettings.KEEP_LINE_BREAKS, myCommonSettings.BLANK_LINES_BEFORE_IMPORTS);
    }
    if (type1 == ActionScriptElementTypes.ACTIONSCRIPT_ATTRIBUTE_LIST) {
      Spacing spacing = getSpacingAfterAttributeList();
      if (spacing != null) return spacing;
    }
    return super.calcSpacing();
  }

  /**
   * Returns the spacing after an AS attribute list, or null for the default spacing.
   * The JS rules for the attribute lists do not know the AS attribute list type.
   */
  private @Nullable Spacing getSpacingAfterAttributeList() {
    PsiElement parent = myParent.getPsi();
    boolean needSpace;
    if (parent instanceof JSFunction || parent instanceof JSParameter) {
      if (BasicTypeScriptElementTypes.PARAMETER_LISTS.contains(type2) || BLOCK_STATEMENTS.contains(type2)) return null;
      needSpace = shouldAddSpaceAfterAttributeList();
    }
    else if (parent instanceof JSVarStatement) {
      if (!JSTokenTypes.VAR_MODIFIERS.contains(type2)) return null;
      needSpace = true;
    }
    else if (parent instanceof JSClass) {
      if (type2 != JSTokenTypes.CLASS_KEYWORD) return null;
      needSpace = true;
    }
    else {
      return null;
    }
    int spaces = needSpace ? 1 : 0;
    return Spacing.createSpacing(spaces, spaces, 0, false, 0);
  }

  @Override
  public void visitAttributeList(ASTNode node) {
    if (type1 == ActionScriptElementTypes.ATTRIBUTE || type2 == ActionScriptElementTypes.ATTRIBUTE) {
      myResult = Spacing.createSpacing(0, 0, 1, myCommonSettings.KEEP_LINE_BREAKS, myCommonSettings.KEEP_BLANK_LINES_IN_CODE);
    }
    else {
      super.visitAttributeList(node);
    }
  }

  private @Nullable ASTNode myDispatchedNode;

  @Override
  public void visitElement(ASTNode node) {
    IElementType type = node.getElementType();
    if (myDispatchedNode != node && ActionScriptSpacingProcessor.isDispatchedType(type)) {
      myDispatchedNode = node;
      try {
        if (type == ActionScriptElementTypes.ACTIONSCRIPT_FUNCTION) {
          visitFunctionDeclaration(node);
        }
        else if (type == ActionScriptElementTypes.ACTIONSCRIPT_FUNCTION_EXPRESSION) {
          visitFunctionExpression(node);
        }
        else {
          visitAttributeList(node);
        }
      }
      finally {
        myDispatchedNode = null;
      }
    }
    else if (type == ActionScriptElementTypes.PACKAGE_STATEMENT) {
      visitPackageStatement();
    }
    else if (type == ActionScriptElementTypes.IMPORT_STATEMENT) {
      if (type1 == JSTokenTypes.IMPORT_KEYWORD && type2 == JSElementTypes.REFERENCE_EXPRESSION) {
        forceSingleSpace(true);
      }
    }
    else if (type == ActionScriptElementTypes.NAMESPACE_DECLARATION) {
      if (type1 == JSTokenTypes.NAMESPACE_KEYWORD || type2 == JSTokenTypes.NAMESPACE_KEYWORD) {
        setSingleSpace(true);
      }
      else if (type1 == JSTokenTypes.EQ || type2 == JSTokenTypes.EQ) {
        setSingleSpace(myCommonSettings.SPACE_AROUND_ASSIGNMENT_OPERATORS);
      }
    }
    else if (type == ActionScriptElementTypes.ATTRIBUTE) {
      if (type1 == JSTokenTypes.COMMA) {
        setSingleSpace(myCommonSettings.SPACE_AFTER_COMMA);
      }
      else if (type2 == JSTokenTypes.COMMA) {
        setSingleSpace(myCommonSettings.SPACE_BEFORE_COMMA);
      }
      else {
        forceSingleSpace(false);
      }
    }
    else if (type == ActionScriptElementTypes.ATTRIBUTE_NAME_VALUE_PAIR) {
      forceSingleSpace(false);
    }
    else {
      super.visitElement(node);
    }
  }

  private void visitPackageStatement() {
    if (type2 == JSTokenTypes.LBRACE) {
      setSpaceBeforeLBraceIfMultiline(myCommonSettings.CLASS_BRACE_STYLE, myCustomSettings.SPACE_BEFORE_CLASS_LBRACE,
                                      myCommonSettings.KEEP_SIMPLE_BLOCKS_IN_ONE_LINE);
    }
    else if (type1 == JSTokenTypes.LBRACE) {
      myResult = Spacing.createSpacing(0, 0, myCommonSettings.BLANK_LINES_AFTER_PACKAGE + 1, myCommonSettings.KEEP_LINE_BREAKS,
                                       myCommonSettings.KEEP_BLANK_LINES_IN_CODE);
    }
    else {
      processBlock();
    }
  }

  @Override
  public void visitEmbeddedContent(final ASTNode node) {
    if (isSourceElement(type1) ||
        isSourceElement(type2) && type1 != JSTokenTypes.DOT ||
        JSTokenTypes.RBRACES.contains(type2)) {
      visitFile(node);
    }
  }

  @Override
  protected boolean isSourceElement(IElementType type) {
    return ActionScriptTokenSets.SOURCE_ELEMENTS.contains(type);
  }

  @Override
  protected boolean shouldKeepCloseToRelatedMembers() {
    JSFunction fun = ActionScriptTokenSets.FUNCTION_DECLARATIONS.contains(type2) ? (JSFunction)myChild2.getPsi() : null;
    JSVariable var = myChild1.getPsi() instanceof JSVarStatement varStatement
                     ? ArrayUtil.getFirstElement(varStatement.getVariables()) : null;

    return var != null &&
           fun != null && (fun.isGetProperty() || fun.isSetProperty()) &&
           StringUtil.equals(JSFormatterUtil.transformVarNameToAccessorName(var.getName(), myCustomSettings), fun.getName());
  }

  @Override
  protected void processBlock(int blankLinesAroundFunction) {
    if (!(isSourceElement(type1) || JSElementTypes.COMMENTS.contains(type1) ||
          isSourceElement(type2) || JSElementTypes.COMMENTS.contains(type2) ||
          type2 == JSTokenTypes.RBRACE)) {
      return;
    }
    if (isInjectedJSHack(type1, type2) || isInjectedJSHack(type2, type1)) {
      myResult = Spacing.getReadOnlySpacing();
      return;
    }

    boolean keepOneLine = false;
    ASTNode superParent = myParent.getTreeParent();
    if (superParent != null) {
      keepOneLine = superParent.getPsi() instanceof JSFunction
                    ? myCommonSettings.KEEP_SIMPLE_METHODS_IN_ONE_LINE : myCommonSettings.KEEP_SIMPLE_BLOCKS_IN_ONE_LINE;
    }
    if (keepOneLine && (type1 == JSTokenTypes.LBRACE || type2 == JSTokenTypes.RBRACE)) {
      int blankLinesSetting = myCommonSettings.KEEP_BLANK_LINES_IN_CODE;
      myResult = Spacing.createDependentLFSpacing(0, 1, myParent.getTextRange(), myCommonSettings.KEEP_LINE_BREAKS, blankLinesSetting);
    }
    else if (ActionScriptElementTypes.IMPORT_STATEMENT == type1 &&
             ActionScriptElementTypes.IMPORT_STATEMENT != type2 &&
             JSTokenTypes.RBRACE != type2) {
      myResult = Spacing.createSpacing(0, 0, 1 + myCommonSettings.BLANK_LINES_AFTER_IMPORTS, myCommonSettings.KEEP_LINE_BREAKS,
                                       myCommonSettings.KEEP_BLANK_LINES_IN_CODE);
    }
    else if (ActionScriptElementTypes.IMPORT_STATEMENT != type1 &&
             JSTokenTypes.LBRACE != type1 &&
             ActionScriptElementTypes.IMPORT_STATEMENT == type2) {
      myResult = Spacing.createSpacing(0, 0, 1 + myCommonSettings.BLANK_LINES_BEFORE_IMPORTS, myCommonSettings.KEEP_LINE_BREAKS,
                                       myCommonSettings.KEEP_BLANK_LINES_IN_CODE);
    }
    else if (ActionScriptElementTypes.IMPORT_STATEMENT == type1 && ActionScriptElementTypes.IMPORT_STATEMENT == type2) {
      myResult = getSpacingBetweenImports();
    }
    else if ((ActionScriptElementTypes.USE_NAMESPACE_DIRECTIVE == type1 &&
              ActionScriptElementTypes.USE_NAMESPACE_DIRECTIVE != type2 &&
              JSTokenTypes.RBRACE != type2) ||
             (ActionScriptElementTypes.USE_NAMESPACE_DIRECTIVE != type1 &&
              JSTokenTypes.LBRACE != type1 &&
              ActionScriptElementTypes.USE_NAMESPACE_DIRECTIVE == type2)) {
      myResult = Spacing.createSpacing(0, 0, 2, myCommonSettings.KEEP_LINE_BREAKS, myCommonSettings.KEEP_BLANK_LINES_IN_CODE);
    }
    else if (JSTokenTypes.LBRACE == type1 && ActionScriptElementTypes.IMPORT_STATEMENT == type2) {
      myResult = Spacing.createSpacing(0, 0, 1, false, 0);
    }
    else if ((ActionScriptTokenSets.FUNCTION_DECLARATIONS.contains(type1) || CLASSES.contains(type1))
             && type2 == JSElementTypes.EMPTY_STATEMENT) {
      setSingleSpace(false);
    }
    else {
      if (JSTokenTypes.LBRACE != type1 && JSTokenTypes.RBRACE != type2) {
        boolean isFunction = needBlankLinesAroundDeclaration(ActionScriptTokenSets.FUNCTION_DECLARATIONS);
        if (!shouldKeepCloseToRelatedMembers() && isFunction) {
          setBlankLines(blankLinesAroundFunction, myCommonSettings.KEEP_BLANK_LINES_IN_CODE);
          return;
        }
      }
      if (isStatementWithLeadingSemicolon()) {
        myResult = Spacing.createSpacing(0, 0, 0, myCommonSettings.KEEP_LINE_BREAKS, myCommonSettings.KEEP_BLANK_LINES_IN_CODE);
      }
      else {
        myResult = Spacing.createSpacing(0, 0, 1, myCommonSettings.KEEP_LINE_BREAKS, myCommonSettings.KEEP_BLANK_LINES_IN_CODE);
      }
    }
  }

  private boolean needBlankLinesAroundDeclaration(@NotNull TokenSet declarations) {
    // don't insert new lines after leading comment
    if (JSElementTypes.COMMENTS.contains(type1) && !JSElementTypes.COMMENTS.contains(type2)) {
      return false;
    }
    if (declarations.contains(type2) || declarations.contains(type1)) {
      return true;
    }
    return JSElementTypes.COMMENTS.contains(type2) && isFollowedBy(myChild2, declarations);
  }

  static boolean isDispatchedType(IElementType type) {
    return type == ActionScriptElementTypes.ACTIONSCRIPT_FUNCTION ||
           type == ActionScriptElementTypes.ACTIONSCRIPT_FUNCTION_EXPRESSION ||
           type == ActionScriptElementTypes.ACTIONSCRIPT_ATTRIBUTE_LIST;
  }

  private static boolean isFollowedBy(@NotNull ASTNode node, @NotNull TokenSet expectedTypes) {
    ASTNode nextNode = node.getTreeNext();
    while (nextNode != null && (nextNode.getElementType() == TokenType.WHITE_SPACE || nextNode.getTextLength() == 0)) {
      nextNode = nextNode.getTreeNext();
    }
    return nextNode != null && expectedTypes.contains(nextNode.getElementType());
  }

  private boolean isStatementWithLeadingSemicolon() {
    boolean isStatement = (type1 == JSElementTypes.EXPRESSION_STATEMENT || type1 == JSElementTypes.VAR_STATEMENT
                           || type1 == JSElementTypes.EMPTY_STATEMENT)
                          && (type2 == JSElementTypes.EXPRESSION_STATEMENT || type2 == JSElementTypes.VAR_STATEMENT);
    if (!isStatement) {
      return false;
    }

    ASTNode lastGrandChild = myChild1.getLastChildNode();
    ASTNode prevGrandChild = lastGrandChild != null ? lastGrandChild.getTreePrev() : null;
    return lastGrandChild != null
           && lastGrandChild.getElementType() == JSTokenTypes.SEMICOLON
           && (prevGrandChild != null
               && prevGrandChild.getElementType() == TokenType.WHITE_SPACE
               && prevGrandChild.textContains('\n')) || type1 == JSElementTypes.EMPTY_STATEMENT;
  }

  private static boolean isInjectedJSHack(final IElementType type1, final IElementType type2) {
    // Following code attempts NOT to reformat '@xxx:bbb.ccc' in var initializers
    return type1 == JSTokenTypes.BAD_CHARACTER && ActionScriptTokenSets.SOURCE_ELEMENTS.contains(type2);
  }

  private Spacing getSpacingBetweenImports() {
    String fqn1 = ((JSImportStatement)myChild1.getPsi()).getImportText();
    String fqn2 = ((JSImportStatement)myChild2.getPsi()).getImportText();
    String rootPackage1 = fqn1 != null && fqn1.contains(".") ? fqn1.substring(0, fqn1.indexOf(".")) : null;
    String rootPackage2 = fqn2 != null && fqn2.contains(".") ? fqn2.substring(0, fqn2.indexOf(".")) : null;
    boolean lineBreak = rootPackage1 != null && rootPackage2 != null && !rootPackage1.equals(rootPackage2);
    return Spacing.createSpacing(0, 0, lineBreak ? 2 : 1, myCommonSettings.KEEP_LINE_BREAKS, myCommonSettings.KEEP_BLANK_LINES_IN_CODE);
  }
}
