package com.intellij.lang.javascript.psi.ecmal4.impl;

import com.intellij.lang.ASTNode;
import com.intellij.lang.javascript.JSElementTypes;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.ecmal4.JSConditionalCompileVariableReference;
import com.intellij.lang.javascript.psi.impl.JSElementImpl;
import com.intellij.psi.tree.IElementType;

/**
 * @author maxim.mossienko
 */
public final class JSConditionalCompileVariableReferenceImpl extends JSElementImpl implements JSConditionalCompileVariableReference {
  public JSConditionalCompileVariableReferenceImpl(final IElementType elementType) {
    super(elementType);
  }

  @Override
  public JSReferenceExpression getExpression() {
    final ASTNode expressionNode = getNode().findChildByType(JSElementTypes.REFERENCE_EXPRESSION);
    return expressionNode != null ? (JSReferenceExpression) expressionNode.getPsi() : null;
  }
}