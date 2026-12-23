package com.intellij.lang.javascript.psi.stubs.impl;

import com.intellij.lang.actionscript.ActionScriptElementTypes;
import com.intellij.lang.javascript.psi.JSElementType;
import com.intellij.lang.javascript.psi.ecmal4.JSAttribute;
import com.intellij.lang.javascript.psi.ecmal4.impl.JSAttributeImpl;
import com.intellij.lang.javascript.psi.stubs.JSAttributeStub;
import com.intellij.psi.stubs.StubElement;
import com.intellij.psi.stubs.StubInputStream;
import com.intellij.psi.tree.IElementType;
import org.jetbrains.annotations.ApiStatus;

import java.io.IOException;

/**
 * @author Maxim.Mossienko
 */
public final class JSAttributeStubImpl extends JSNamedObjectStubBase<JSAttribute> implements JSAttributeStub {
  public JSAttributeStubImpl(JSAttribute clazz, final StubElement parent, final JSElementType<JSAttribute> elementType) {
    super(clazz, parent, elementType, 0);
  }

  public JSAttributeStubImpl(final StubInputStream dataStream, final StubElement parentStub, final IElementType elementType) throws IOException {
    super(dataStream, parentStub, elementType);
  }

  /**
   * Used only by AS3InterfaceStubDumper, don't use in new code
   */
  @ApiStatus.Obsolete
  public JSAttributeStubImpl(final String name, final StubElement parentStub) {
    super(name, parentStub, ActionScriptElementTypes.ATTRIBUTE, 0);
  }

  @Override
  public JSAttribute createPsi() {
    return new JSAttributeImpl(this);
  }
}
