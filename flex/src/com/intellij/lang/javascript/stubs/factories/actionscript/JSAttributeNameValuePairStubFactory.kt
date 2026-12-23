package com.intellij.lang.javascript.stubs.factories.actionscript

import com.intellij.lang.actionscript.ActionScriptElementTypes.ATTRIBUTE_NAME_VALUE_PAIR
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeNameValuePair
import com.intellij.lang.javascript.psi.stubs.JSAttributeNameValuePairStub
import com.intellij.lang.javascript.psi.stubs.impl.JSAttributeNameValuePairStubImpl
import com.intellij.lang.javascript.stubs.factories.JSStubFactory
import com.intellij.psi.PsiElement
import com.intellij.psi.stubs.StubElement

internal class JSAttributeNameValuePairStubFactory : JSStubFactory<JSAttributeNameValuePairStub, JSAttributeNameValuePair>({ ATTRIBUTE_NAME_VALUE_PAIR }) {
  override fun createStub(psi: JSAttributeNameValuePair, parentStub: StubElement<out PsiElement>?): JSAttributeNameValuePairStub =
    JSAttributeNameValuePairStubImpl(psi, parentStub, elementType)
}