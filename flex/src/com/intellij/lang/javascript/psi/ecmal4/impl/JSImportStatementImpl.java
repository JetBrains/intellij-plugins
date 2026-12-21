/*
 * Copyright 2000-2005 JetBrains s.r.o.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.intellij.lang.javascript.psi.ecmal4.impl;

import com.intellij.lang.ASTNode;
import com.intellij.lang.Language;
import com.intellij.lang.actionscript.ActionScriptElementTypes;
import com.intellij.lang.javascript.JSElementTypes;
import com.intellij.lang.javascript.flex.FlexSupportLoader;
import com.intellij.lang.javascript.psi.JSElementVisitor;
import com.intellij.lang.javascript.psi.ecmal4.ActionScriptElementVisitor;
import com.intellij.lang.javascript.psi.ecmal4.JSImportStatement;
import com.intellij.lang.javascript.psi.impl.JSStubbedStatementImpl;
import com.intellij.lang.javascript.psi.stubs.JSImportStatementStub;
import com.intellij.psi.PsiElementVisitor;
import com.intellij.psi.TokenType;
import com.intellij.psi.xml.XmlAttributeValue;
import com.intellij.util.IncorrectOperationException;
import org.jetbrains.annotations.NotNull;

/**
 * @author Maxim.Mossienko
 */
public final class JSImportStatementImpl extends JSStubbedStatementImpl<JSImportStatementStub> implements JSImportStatement {

  /**
   * Returns ActionScript for the elements of decompiled SWF files too. The language of such a file is not a JavaScript dialect.
   */
  @Override
  public @NotNull Language getLanguage() {
    return FlexSupportLoader.ECMA_SCRIPT_L4;
  }

  public JSImportStatementImpl(final ASTNode node) {
    super(node);
  }

  public JSImportStatementImpl(final JSImportStatementStub stub) {
    super(stub, ActionScriptElementTypes.IMPORT_STATEMENT);
  }

  @Override
  public void accept(@NotNull PsiElementVisitor visitor) {
    if (visitor instanceof ActionScriptElementVisitor) {
      ((ActionScriptElementVisitor)visitor).visitJSImportStatement(this);
    }
    else if (visitor instanceof JSElementVisitor) {
      ((JSElementVisitor)visitor).visitJSStatement(this);
    }
    else {
      visitor.visitElement(this);
    }
  }

  @Override
  public String getImportText() {
    final JSImportStatementStub stub = getGreenStub();
    if (stub != null) return stub.getImportText();
    final ASTNode node = getNode().findChildByType(JSElementTypes.REFERENCE_EXPRESSION);
    return node != null ? node.getText() : null;
  }

  @Override
  public void delete() throws IncorrectOperationException {
    if (getContainingFile().getContext() instanceof XmlAttributeValue) {
      ASTNode nextSibling = getNode().getTreeNext();
      // TODO until we implement fomatting in the injected JS attributes in MXML
      // don't kill linebreak, otherwise injection will be broken
      if (nextSibling != null && nextSibling.getElementType() == TokenType.WHITE_SPACE && !nextSibling.getText().contains("\n")) {
        getNode().getTreeParent().removeChild(nextSibling);
      }
    }
    super.delete();
  }
}