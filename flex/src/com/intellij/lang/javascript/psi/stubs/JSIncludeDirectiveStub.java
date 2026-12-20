package com.intellij.lang.javascript.psi.stubs;

import com.intellij.lang.javascript.psi.ecmal4.JSIncludeDirective;
import com.intellij.psi.stubs.StubElement;

/**
 * @author Maxim.Mossienko
 */
public interface JSIncludeDirectiveStub extends JSStubElement<JSIncludeDirective>, StubElement<JSIncludeDirective> {
  String getIncludeText();
}