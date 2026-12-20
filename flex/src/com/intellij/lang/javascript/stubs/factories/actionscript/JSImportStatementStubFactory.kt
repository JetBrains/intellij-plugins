package com.intellij.lang.javascript.stubs.factories.actionscript

import com.intellij.lang.actionscript.ActionScriptElementTypes.IMPORT_STATEMENT
import com.intellij.lang.javascript.psi.ecmal4.JSImportStatement
import com.intellij.lang.javascript.psi.stubs.JSImportStatementStub
import com.intellij.lang.javascript.psi.stubs.impl.JSImportStatementStubImpl
import com.intellij.lang.javascript.stubs.factories.JSStubFactory
import com.intellij.psi.PsiElement
import com.intellij.psi.stubs.StubElement

internal class JSImportStatementStubFactory : JSStubFactory<JSImportStatementStub, JSImportStatement>({ IMPORT_STATEMENT }) {
  override fun createStub(psi: JSImportStatement, parentStub: StubElement<out PsiElement>?): JSImportStatementStub =
    JSImportStatementStubImpl(psi, parentStub, elementType)
}