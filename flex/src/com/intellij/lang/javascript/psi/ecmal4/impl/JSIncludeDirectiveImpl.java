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
import com.intellij.lang.actionscript.ActionScriptElementTypes;
import com.intellij.lang.javascript.JSTokenTypes;
import com.intellij.lang.javascript.psi.JSElementVisitor;
import com.intellij.lang.javascript.psi.ecmal4.ActionScriptElementVisitor;
import com.intellij.lang.javascript.psi.ecmal4.JSIncludeDirective;
import com.intellij.lang.javascript.psi.impl.JSStubbedStatementImpl;
import com.intellij.lang.javascript.psi.stubs.JSIncludeDirectiveStub;
import com.intellij.openapi.util.SystemInfo;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiElementVisitor;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiReference;
import com.intellij.psi.impl.source.resolve.reference.impl.providers.FileReference;
import com.intellij.psi.impl.source.resolve.reference.impl.providers.FileReferenceSet;
import com.intellij.psi.util.PsiUtilCore;
import org.jetbrains.annotations.NotNull;

/**
 * @author Maxim.Mossienko
 */
public final class JSIncludeDirectiveImpl extends JSStubbedStatementImpl<JSIncludeDirectiveStub> implements JSIncludeDirective {
  public JSIncludeDirectiveImpl(final ASTNode node) {
    super(node);
  }

  public JSIncludeDirectiveImpl(final JSIncludeDirectiveStub stub) {
    super(stub, ActionScriptElementTypes.INCLUDE_DIRECTIVE);
  }

  @Override
  public void accept(@NotNull PsiElementVisitor visitor) {
    if (visitor instanceof ActionScriptElementVisitor) {
      ((ActionScriptElementVisitor)visitor).visitJSIncludeDirective(this);
    }
    else if (visitor instanceof JSElementVisitor) {
      ((JSElementVisitor)visitor).visitJSStatement(this);
    }
    else {
      visitor.visitElement(this);
    }
  }

  @Override
  public PsiReference @NotNull [] getReferences() {
    ASTNode node = getIncludedFileNode();

    if (node != null) {
      PsiElement psi = node.getPsi();
      return new FileReferenceSet(StringUtil.stripQuotesAroundValue(node.getText()), this, psi.getStartOffsetInParent() + 1, null,
                                  isCaseSensitive()).getAllReferences();
    }
    return PsiReference.EMPTY_ARRAY;
  }

  private boolean isCaseSensitive() {
    VirtualFile virtualFile = PsiUtilCore.getVirtualFile(this);
    return virtualFile == null ? SystemInfo.isFileSystemCaseSensitive : virtualFile.isCaseSensitive();
  }

  private ASTNode getIncludedFileNode() {
    ASTNode node = getNode().findChildByType(JSTokenTypes.STRING_LITERAL);
    if (node == null) getNode().findChildByType(JSTokenTypes.SINGLE_QUOTE_STRING_LITERAL);
    return node;
  }

  @Override
  public String getIncludeText() {
    final JSIncludeDirectiveStub stub = getGreenStub();
    if (stub != null) return stub.getIncludeText();
    final ASTNode astNode = getIncludedFileNode();

    return astNode != null ? StringUtil.stripQuotesAroundValue(astNode.getText()) : null;
  }

  @Override
  public PsiFile resolveFile() {
    final String includeText = getIncludeText();
    if (includeText == null) return null;
    final FileReference[] references =
      new FileReferenceSet(includeText, this, 0, null, isCaseSensitive()).getAllReferences();

    if (references.length > 0) {
      final PsiElement element = references[references.length - 1].resolve();
      if (element instanceof PsiFile) {
        return (PsiFile)element;
      }
    }
    return null;
  }
}