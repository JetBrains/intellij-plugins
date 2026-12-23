package com.intellij.lang.javascript.stubs.serializers.actionscript

import com.intellij.lang.actionscript.ActionScriptElementTypes.ATTRIBUTE_NAME_VALUE_PAIR
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeNameValuePair
import com.intellij.lang.javascript.psi.stubs.JSAttributeNameValuePairStub
import com.intellij.lang.javascript.psi.stubs.impl.JSAttributeNameValuePairStubImpl
import com.intellij.lang.javascript.stubs.serializers.JSStubSerializer
import com.intellij.psi.stubs.StubElement
import com.intellij.psi.stubs.StubInputStream

internal class JSAttributeNameValuePairStubSerializer : JSStubSerializer<JSAttributeNameValuePairStub, JSAttributeNameValuePair>({ ATTRIBUTE_NAME_VALUE_PAIR }) {
  override fun deserialize(dataStream: StubInputStream, parentStub: StubElement<*>?): JSAttributeNameValuePairStub =
    JSAttributeNameValuePairStubImpl(dataStream, parentStub, elementType)
}