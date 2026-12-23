// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.formatter;

import com.intellij.formatting.Block;
import com.intellij.formatting.ChildAttributes;
import com.intellij.formatting.Indent;
import com.intellij.lang.ASTNode;
import com.intellij.lang.actionscript.ActionScriptElementTypes;
import com.intellij.lang.actionscript.ActionScriptTokenSets;
import com.intellij.lang.javascript.JSElementTypes;
import com.intellij.lang.javascript.JSTokenTypes;
import com.intellij.lang.javascript.formatter.blocks.CompositeJSBlock;
import com.intellij.lang.javascript.formatter.blocks.JSBlock;
import com.intellij.lang.javascript.formatter.blocks.SubBlockVisitor;
import com.intellij.lang.javascript.formatter.blocks.alignment.ASTNodeBasedAlignmentFactory;
import com.intellij.lang.javascript.types.JSClassElementTypeBase;
import com.intellij.psi.TokenType;
import com.intellij.psi.tree.IElementType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The blocks of the ActionScript code: the AS functions, the AS attribute lists and the package members.
 */
public class ActionScriptSubBlockVisitor extends SubBlockVisitor {
  public ActionScriptSubBlockVisitor(@Nullable JSBlock block,
                                     @Nullable ASTNodeBasedAlignmentFactory alignmentFactory,
                                     @NotNull JSBlockContext jsBlockContext) {
    super(block, alignmentFactory, jsBlockContext);
    myParentBlock = block;
    mySharedAlignmentFactory = alignmentFactory;
    myContext = jsBlockContext;
  }

  private final @Nullable JSBlock myParentBlock;
  private final @Nullable ASTNodeBasedAlignmentFactory mySharedAlignmentFactory;
  private final @NotNull JSBlockContext myContext;

  private @Nullable ASTNode myDispatchedNode;

  @Override
  public void visitElement(ASTNode node) {
    IElementType type = node.getElementType();
    if (myDispatchedNode != node && ActionScriptSpacingProcessor.isDispatchedType(type)) {
      myDispatchedNode = node;
      try {
        if (type == ActionScriptElementTypes.ACTIONSCRIPT_FUNCTION) {
          visitFunctionDeclaration(node);
        }
        else if (type == ActionScriptElementTypes.ACTIONSCRIPT_FUNCTION_EXPRESSION) {
          visitFunctionExpression(node);
        }
        else {
          visitAttributeList(node);
        }
      }
      finally {
        myDispatchedNode = null;
      }
    }
    else if (type == ActionScriptElementTypes.PACKAGE_STATEMENT) {
      visitPackageStatement(node);
    }
    else {
      super.visitElement(node);
    }
  }

  /**
   * Puts the package body from "{" to "}" into one composite block.
   * The composite block gives the indent of a new package child.
   */
  private void visitPackageStatement(@NotNull ASTNode node) {
    Indent sharedSmartIndent = Indent.getSmartIndent(Indent.Type.CONTINUATION);
    List<Block> bodyBlocks = null;
    for (ASTNode child = node.getFirstChildNode(); child != null; child = child.getTreeNext()) {
      if (child.getElementType() == TokenType.WHITE_SPACE || child.getTextLength() == 0) continue;
      Block childBlock = myContext.createBlock(child, getWrap(node, child, null), null, getIndent(node, child, sharedSmartIndent),
                                               mySharedAlignmentFactory, myParentBlock);
      IElementType childType = child.getElementType();
      if (childType == JSTokenTypes.LBRACE && bodyBlocks == null) {
        bodyBlocks = new ArrayList<>();
        bodyBlocks.add(childBlock);
      }
      else if (childType == JSTokenTypes.RBRACE && bodyBlocks != null) {
        bodyBlocks.add(childBlock);
        addBlock(new PackageBodyBlock(bodyBlocks, node));
        bodyBlocks = null;
      }
      else if (bodyBlocks != null) {
        bodyBlocks.add(childBlock);
      }
      else {
        addBlock(childBlock);
      }
    }
    if (bodyBlocks != null) {
      bodyBlocks.forEach(this::addBlock);
    }
  }

  private final class PackageBodyBlock extends CompositeJSBlock {
    PackageBodyBlock(@NotNull List<Block> childBlocks, @NotNull ASTNode packageNode) {
      super(childBlocks, myContext.createSpacingStrategy(packageNode), Indent.getNoneIndent(), packageNode.getElementType(), myContext);
    }

    @Override
    public @NotNull ChildAttributes getChildAttributes(int newChildIndex) {
      Indent indent = getPackageChildIndent();
      return new ChildAttributes(indent, null);
    }
  }

  @Override
  protected @Nullable Indent getIndent(ASTNode node, ASTNode child, @Nullable Indent sharedSmartIndent) {
    IElementType nodeElementType = node.getElementType();
    IElementType childElementType = child.getElementType();
    if (nodeElementType == ActionScriptElementTypes.PACKAGE_STATEMENT) {
      if (ActionScriptSpacingProcessor.isPackageContent(childElementType)) {
        return getPackageChildIndent();
      }
      return Indent.getNoneIndent();
    }
    if (nodeElementType == ActionScriptElementTypes.ACTIONSCRIPT_ATTRIBUTE_LIST ||
        childElementType == ActionScriptElementTypes.ACTIONSCRIPT_ATTRIBUTE_LIST) {
      return Indent.getNoneIndent();
    }
    if (nodeElementType == ActionScriptElementTypes.ACTIONSCRIPT_FUNCTION) {
      if (childElementType == JSTokenTypes.COLON) {
        return Indent.getContinuationIndent();
      }
      if (!JSElementTypes.BLOCK_STATEMENTS.contains(childElementType)) {
        return Indent.getNoneIndent();
      }
    }
    if (nodeElementType == ActionScriptElementTypes.ACTIONSCRIPT_FUNCTION_EXPRESSION) {
      ASTNode parent = node.getTreeParent();
      if (childElementType == JSTokenTypes.FUNCTION_KEYWORD ||
          parent != null && parent.getElementType() == JSElementTypes.ARGUMENT_LIST &&
          JSElementTypes.BLOCK_STATEMENTS.contains(childElementType)) {
        return Indent.getNoneIndent();
      }
    }
    if ((JSElementTypes.BLOCK_STATEMENTS.contains(nodeElementType) || nodeElementType instanceof JSClassElementTypeBase) &&
        ActionScriptTokenSets.SOURCE_ELEMENTS.contains(childElementType)) {
      return Indent.getNormalIndent();
    }
    return super.getIndent(node, child, sharedSmartIndent);
  }

  private @NotNull Indent getPackageChildIndent() {
    boolean indent = ((ECMA4CodeStyleSettings)myCustomSettings).INDENT_PACKAGE_CHILDREN == JSCodeStyleSettings.INDENT;
    return indent ? Indent.getNormalIndent() : Indent.getNoneIndent();
  }
}
