package com.intellij.lang.javascript.psi.stubs.impl;


import com.intellij.lang.actionscript.ActionScriptElementTypes;
import com.intellij.lang.actionscript.psi.ActionScriptPsiImplUtil;
import com.intellij.lang.javascript.index.flags.BooleanStructureElement;
import com.intellij.lang.javascript.index.flags.FlagsStructure;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.impl.ActionScriptAttributeListImpl;
import com.intellij.psi.stubs.StubElement;
import com.intellij.psi.stubs.StubInputStream;
import com.intellij.psi.stubs.StubOutputStream;
import com.intellij.psi.tree.IElementType;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;

public final class ActionScriptAttributeListStubImpl extends JSAttributeListStubImpl {
  private static final BooleanStructureElement HAS_CONDITIONAL_PROPERTY_FLAG = new BooleanStructureElement();

  private static final FlagsStructure FLAGS_STRUCTURE = new FlagsStructure(
    JSAttributeListStubImpl.FLAGS_STRUCTURE,
    HAS_CONDITIONAL_PROPERTY_FLAG
  );

  private final @Nullable String myNamespace;
  private final @Nullable String myResolvedNamespace;

  public ActionScriptAttributeListStubImpl(JSAttributeList clazz,
                                           StubElement parent,
                                           @NotNull IElementType elementType) {
    super(clazz, parent, elementType,
          writeFlag(0, FLAGS_STRUCTURE, HAS_CONDITIONAL_PROPERTY_FLAG,
                    ActionScriptPsiImplUtil.getConditionalCompileVariableReference(clazz) != null));
    myNamespace = ActionScriptPsiImplUtil.getNamespace(clazz);
    myResolvedNamespace = ActionScriptAttributeListImpl.UNKNOWN_NAMESPACE;
  }

  public ActionScriptAttributeListStubImpl(StubInputStream dataStream,
                                           StubElement parentStub,
                                           @NotNull IElementType elementType) throws IOException {
    super(dataStream, parentStub, elementType);
    myNamespace = dataStream.readNameString();
    myResolvedNamespace = dataStream.readNameString();
  }

  /**
   * Used only by AS3InterfaceStubDumper, don't use in new code
   */
  @ApiStatus.Obsolete
  public ActionScriptAttributeListStubImpl(StubElement parentStub,
                                           String namespace,
                                           String resolvedNamespace,
                                           JSAttributeList.AccessType accessType,
                                           JSAttributeList.ModifierType... modifiers) {
    super(parentStub, accessType, ActionScriptElementTypes.ACTIONSCRIPT_ATTRIBUTE_LIST, modifiers);
    myNamespace = namespace;
    myResolvedNamespace = resolvedNamespace;
  }

  @Override
  public JSAttributeList createPsi() {
    return new ActionScriptAttributeListImpl(this, ActionScriptElementTypes.ACTIONSCRIPT_ATTRIBUTE_LIST);
  }

  @Override
  public void serialize(StubOutputStream dataStream) throws IOException {
    super.serialize(dataStream);
    dataStream.writeName(myNamespace);
    dataStream.writeName(myResolvedNamespace);
  }

  public @Nullable String getNamespace() {
    return myNamespace;
  }

  public @Nullable String getResolvedNamespace() {
    return myResolvedNamespace;
  }

  public boolean hasConditionalCompilerVariable() {
    return readFlag(HAS_CONDITIONAL_PROPERTY_FLAG);
  }

  @Override
  protected @NotNull FlagsStructure getFlagsStructure() {
    return FLAGS_STRUCTURE;
  }
}
