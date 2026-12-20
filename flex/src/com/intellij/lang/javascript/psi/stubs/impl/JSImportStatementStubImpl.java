package com.intellij.lang.javascript.psi.stubs.impl;

import com.intellij.lang.javascript.psi.JSElementType;
import com.intellij.lang.javascript.psi.ecmal4.JSImportStatement;
import com.intellij.lang.javascript.psi.ecmal4.impl.JSImportStatementImpl;
import com.intellij.lang.javascript.psi.stubs.JSImportStatementStub;
import com.intellij.psi.stubs.StubElement;
import com.intellij.psi.stubs.StubInputStream;
import com.intellij.psi.stubs.StubOutputStream;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;

/**
 * @author Maxim.Mossienko
 */
public final class JSImportStatementStubImpl extends JSStubBase<JSImportStatement> implements JSImportStatementStub {
  private final @Nullable String myImportText;

  public JSImportStatementStubImpl(final StubInputStream dataStream, final StubElement parentStub,
                                   @NotNull JSElementType<JSImportStatement> type) throws IOException {
    super(dataStream, parentStub, type);
    myImportText = dataStream.readNameString();
  }

  public JSImportStatementStubImpl(final JSImportStatement psi,
                                        final StubElement parentStub,
                                        @NotNull JSElementType<JSImportStatement> type) {
    super(psi, parentStub, type);

    myImportText = psi.getImportText();
  }

  @Override
  public JSImportStatement createPsi() {
    return new JSImportStatementImpl(this);
  }
  
  @Override
  public void serialize(final StubOutputStream dataStream) throws IOException {
    super.serialize(dataStream);
    dataStream.writeName(myImportText);
  }

  @Override
  public @Nullable String getImportText() {
    return myImportText;
  }
}
