package com.intellij.lang.javascript.stubs.factories.actionscript

import com.intellij.lang.actionscript.ActionScriptElementTypes.ATTRIBUTE
import com.intellij.lang.javascript.psi.ecmal4.JSAttribute
import com.intellij.lang.javascript.psi.stubs.JSAttributeStub
import com.intellij.lang.javascript.psi.stubs.impl.JSAttributeStubImpl
import com.intellij.lang.javascript.stubs.factories.JSStubFactory
import com.intellij.psi.PsiElement
import com.intellij.psi.stubs.StubElement

internal class JSAttributeStubFactory : JSStubFactory<JSAttributeStub, JSAttribute>({ ATTRIBUTE }) {
  override fun createStub(psi: JSAttribute, parentStub: StubElement<out PsiElement>?): JSAttributeStub =
    JSAttributeStubImpl(psi, parentStub, elementType)
}