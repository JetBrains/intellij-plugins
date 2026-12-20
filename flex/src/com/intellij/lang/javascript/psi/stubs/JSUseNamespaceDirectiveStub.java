package com.intellij.lang.javascript.psi.stubs;

import com.intellij.lang.javascript.psi.ecmal4.JSUseNamespaceDirective;
import com.intellij.psi.stubs.StubElement;

/**
 * @author Maxim.Mossienko
 */
public interface JSUseNamespaceDirectiveStub extends JSStubElement<JSUseNamespaceDirective>, StubElement<JSUseNamespaceDirective> {
  String getNamespaceToUse();
}
