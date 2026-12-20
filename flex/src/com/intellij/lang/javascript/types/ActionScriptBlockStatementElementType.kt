package com.intellij.lang.javascript.types

import com.intellij.lang.ASTNode
import com.intellij.lang.javascript.psi.ecmal4.impl.ActionScriptBlockStatementImpl

class ActionScriptBlockStatementElementType : JSBlockStatementEagerElementType("ACTIONSCRIPT_BLOCK_STATEMENT") {
  override fun createCompositeNode(): ASTNode {
    return ActionScriptBlockStatementImpl(this)
  }
}
