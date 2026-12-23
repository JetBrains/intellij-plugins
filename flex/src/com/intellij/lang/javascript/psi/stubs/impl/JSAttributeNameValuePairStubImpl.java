package com.intellij.lang.javascript.psi.stubs.impl;

import com.intellij.lang.actionscript.ActionScriptElementTypes;
import com.intellij.lang.javascript.psi.JSElementType;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeNameValuePair;
import com.intellij.lang.javascript.psi.ecmal4.impl.JSAttributeNameValuePairImpl;
import com.intellij.lang.javascript.psi.stubs.JSAttributeNameValuePairStub;
import com.intellij.psi.stubs.StubElement;
import com.intellij.psi.stubs.StubInputStream;
import com.intellij.psi.stubs.StubOutputStream;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;

/**
 * @author Maxim.Mossienko
 */
public final class JSAttributeNameValuePairStubImpl extends JSNamedObjectStubBase<JSAttributeNameValuePair> implements JSAttributeNameValuePairStub {
  private final @Nullable String myValue;

  public JSAttributeNameValuePairStubImpl(final StubInputStream dataStream, final StubElement parentStub,
                                          @NotNull JSElementType<JSAttributeNameValuePair> type) throws IOException {
    super(dataStream,parentStub, type);
    myValue = dataStream.readNameString();
  }

  public JSAttributeNameValuePairStubImpl(final JSAttributeNameValuePair psi,
                                        final StubElement parentStub,
                                        @NotNull JSElementType<JSAttributeNameValuePair> type) {
    super(psi, parentStub, type, 0);
    myValue = psi.getSimpleValue();
  }

  /**
   * Used only by AS3InterfaceStubDumper, don't use in new code
   */
  @ApiStatus.Obsolete
  public JSAttributeNameValuePairStubImpl(String name, final @Nullable String value, final StubElement parentStub) {
    super(name, parentStub, ActionScriptElementTypes.ATTRIBUTE_NAME_VALUE_PAIR, 0);
    myValue = value;
  }

  @Override
  public JSAttributeNameValuePair createPsi() {
    return new JSAttributeNameValuePairImpl(this);
  }

  @Override
  public @Nullable String getValue() {
    return myValue;
  }

  @Override
  public void serialize(final StubOutputStream dataStream) throws IOException {
    super.serialize(dataStream);
    dataStream.writeName(myValue);
  }
}
