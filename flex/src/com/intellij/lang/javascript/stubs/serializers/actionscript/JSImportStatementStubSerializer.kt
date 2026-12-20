package com.intellij.lang.javascript.stubs.serializers.actionscript

import com.intellij.lang.actionscript.ActionScriptElementTypes.IMPORT_STATEMENT
import com.intellij.lang.javascript.psi.ecmal4.JSImportStatement
import com.intellij.lang.javascript.psi.stubs.JSImportStatementStub
import com.intellij.lang.javascript.psi.stubs.impl.JSImportStatementStubImpl
import com.intellij.lang.javascript.stubs.serializers.JSStubSerializer
import com.intellij.psi.stubs.StubElement
import com.intellij.psi.stubs.StubInputStream

internal class JSImportStatementStubSerializer : JSStubSerializer<JSImportStatementStub, JSImportStatement>({ IMPORT_STATEMENT }) {
  override fun deserialize(dataStream: StubInputStream, parentStub: StubElement<*>?): JSImportStatementStub =
    JSImportStatementStubImpl(dataStream, parentStub, elementType)
}