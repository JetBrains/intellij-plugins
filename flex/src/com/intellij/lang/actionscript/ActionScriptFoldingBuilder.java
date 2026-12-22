// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.actionscript;

import com.intellij.lang.ASTNode;
import com.intellij.lang.folding.FoldingDescriptor;
import com.intellij.lang.javascript.JSTokenTypes;
import com.intellij.lang.javascript.folding.JavaScriptFoldingBuilder;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.util.TextRange;
import com.intellij.psi.tree.TokenSet;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * The JavaScript folding with the ActionScript package bodies and import statements.
 */
public final class ActionScriptFoldingBuilder extends JavaScriptFoldingBuilder {
  private static final TokenSet IMPORT_TOKEN_TYPES = TokenSet.create(ActionScriptElementTypes.IMPORT_STATEMENT);

  @Override
  protected ASTNode appendDescriptors(ASTNode node, Document document, List<? super FoldingDescriptor> descriptors) {
    if (node.getElementType() == ActionScriptElementTypes.PACKAGE_STATEMENT) {
      ASTNode lbrace = node.findChildByType(JSTokenTypes.LBRACE);
      if (lbrace != null) {
        TextRange range = new TextRange(lbrace.getStartOffset(), node.getTextRange().getEndOffset());
        if (range.getLength() > 1) {
          descriptors.add(new FoldingDescriptor(node, range, null, getBlockPlaceholderText()));
        }
      }
    }
    return super.appendDescriptors(node, document, descriptors);
  }

  @Override
  protected @NotNull TokenSet getImportTokenTypes() {
    return TokenSet.orSet(super.getImportTokenTypes(), IMPORT_TOKEN_TYPES);
  }
}
