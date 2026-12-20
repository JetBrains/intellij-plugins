package com.intellij.lang.javascript.psi.stubs.impl;

import com.intellij.lang.javascript.psi.JSElementType;
import com.intellij.lang.javascript.psi.ecmal4.JSPackageStatement;
import com.intellij.lang.javascript.psi.ecmal4.impl.JSPackageStatementImpl;
import com.intellij.lang.javascript.psi.stubs.JSPackageStatementStub;
import com.intellij.psi.stubs.StubElement;
import com.intellij.psi.stubs.StubInputStream;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;

/**
 * @author Maxim.Mossienko
 */
public final class JSPackageStatementStubImpl extends JSQualifiedObjectStubBase<JSPackageStatement> implements JSPackageStatementStub {
  public JSPackageStatementStubImpl(final StubInputStream dataStream, final StubElement parentStub,
                                    @NotNull JSElementType<JSPackageStatement> type) throws IOException {
    super(dataStream, parentStub, type);
  }

  public JSPackageStatementStubImpl(final JSPackageStatement psi,
                                        final StubElement parentStub,
                                        @NotNull JSElementType<JSPackageStatement> type) {
    super(psi,parentStub, type, 0);
  }

  @Override
  public JSPackageStatement createPsi() {
    return new JSPackageStatementImpl(this);
  }


}