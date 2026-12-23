package com.intellij.lang.javascript.stubs.serializers.actionscript

import com.intellij.lang.actionscript.ActionScriptElementTypes.ATTRIBUTE
import com.intellij.lang.javascript.psi.ecmal4.JSAttribute
import com.intellij.lang.javascript.psi.stubs.JSAttributeStub
import com.intellij.lang.javascript.psi.stubs.impl.JSAttributeStubImpl
import com.intellij.lang.javascript.stubs.serializers.JSStubSerializer
import com.intellij.psi.stubs.StubElement
import com.intellij.psi.stubs.StubInputStream

internal class JSAttributeStubSerializer : JSStubSerializer<JSAttributeStub, JSAttribute>({ ATTRIBUTE }) {
  override fun deserialize(dataStream: StubInputStream, parentStub: StubElement<*>?): JSAttributeStub =
    JSAttributeStubImpl(dataStream, parentStub, elementType)
}