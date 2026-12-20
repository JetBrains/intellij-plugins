package com.intellij.lang.javascript.psi.ecmal4;

import com.intellij.lang.javascript.psi.JSElement;
import com.intellij.lang.javascript.psi.JSReferenceExpression;

/**
 * ActionScript only.
 * @author maxim.mossienko
 */
public interface JSConditionalCompileVariableReference extends JSElement {
  JSReferenceExpression getExpression();
}