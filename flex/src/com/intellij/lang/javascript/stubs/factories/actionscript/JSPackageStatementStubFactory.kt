package com.intellij.lang.javascript.stubs.factories.actionscript

import com.intellij.lang.actionscript.ActionScriptElementTypes.PACKAGE_STATEMENT
import com.intellij.lang.javascript.psi.ecmal4.JSPackageStatement
import com.intellij.lang.javascript.psi.stubs.JSPackageStatementStub
import com.intellij.lang.javascript.psi.stubs.impl.JSPackageStatementStubImpl
import com.intellij.lang.javascript.stubs.factories.JSStubFactory
import com.intellij.psi.PsiElement
import com.intellij.psi.stubs.StubElement

internal class JSPackageStatementStubFactory : JSStubFactory<JSPackageStatementStub, JSPackageStatement>({ PACKAGE_STATEMENT }) {
  override fun createStub(psi: JSPackageStatement, parentStub: StubElement<out PsiElement>?): JSPackageStatementStub =
    JSPackageStatementStubImpl(psi, parentStub, elementType)
}