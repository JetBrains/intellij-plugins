package com.intellij.lang.javascript.psi.stubs;

import com.intellij.lang.javascript.psi.ecmal4.JSImportStatement;
import com.intellij.psi.stubs.StubElement;

/**
 * @author Maxim.Mossienko
 */
public interface JSImportStatementStub extends JSStubElement<JSImportStatement>, StubElement<JSImportStatement> {
  String getImportText();
}
