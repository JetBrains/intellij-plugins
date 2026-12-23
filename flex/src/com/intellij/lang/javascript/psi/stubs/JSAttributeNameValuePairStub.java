package com.intellij.lang.javascript.psi.stubs;

import com.intellij.lang.javascript.psi.ecmal4.JSAttributeNameValuePair;
import com.intellij.psi.stubs.StubElement;

/**
 * @author Maxim.Mossienko
 */
public interface JSAttributeNameValuePairStub extends JSStubElement<JSAttributeNameValuePair>, StubElement<JSAttributeNameValuePair> {
  String getValue();
  String getName();
}