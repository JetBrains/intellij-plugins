package com.intellij.lang.javascript.stubs.serializers.actionscript

import com.intellij.lang.actionscript.ActionScriptElementTypes.PACKAGE_STATEMENT
import com.intellij.lang.javascript.psi.ecmal4.JSPackageStatement
import com.intellij.lang.javascript.psi.stubs.JSPackageStatementStub
import com.intellij.lang.javascript.psi.stubs.impl.JSPackageStatementStubImpl
import com.intellij.lang.javascript.stubs.serializers.JSStubSerializer
import com.intellij.psi.stubs.StubElement
import com.intellij.psi.stubs.StubInputStream

internal class JSPackageStatementStubSerializer : JSStubSerializer<JSPackageStatementStub, JSPackageStatement>({ PACKAGE_STATEMENT }) {
  override fun deserialize(dataStream: StubInputStream, parentStub: StubElement<*>?): JSPackageStatementStub =
    JSPackageStatementStubImpl(dataStream, parentStub, elementType)
}