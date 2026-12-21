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
import com.intellij.lang.actionscript.ActionScriptTokenSets;
import com.intellij.lang.actionscript.psi.ActionScriptPsiImplUtil;
import com.intellij.lang.javascript.JSElementTypes;
import com.intellij.lang.javascript.JSTokenTypes;
import com.intellij.lang.javascript.flex.FlexSupportLoader;
import com.intellij.lang.javascript.psi.JSElementVisitor;
import com.intellij.lang.javascript.psi.JSNamespace;
import com.intellij.lang.javascript.psi.JSQualifiedName;
import com.intellij.lang.javascript.psi.ecmal4.ActionScriptElementVisitor;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSNamespaceDeclaration;
import com.intellij.lang.javascript.psi.ecmal4.XmlBackedJSClass;
import com.intellij.lang.javascript.psi.impl.JSChangeUtil;
import com.intellij.lang.javascript.psi.impl.JSPsiImplUtils;
import com.intellij.lang.javascript.psi.impl.JSStubbedStatementImpl;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.stubs.JSNamespaceDeclarationStub;
import com.intellij.lang.javascript.psi.types.JSContext;
import com.intellij.lang.javascript.psi.types.JSNamedTypeFactory;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiElementVisitor;
import com.intellij.psi.ResolveState;
import com.intellij.psi.scope.PsiScopeProcessor;
import com.intellij.psi.tree.IElementType;
import com.intellij.ui.IconManager;
import com.intellij.ui.PlatformIcons;
import com.intellij.util.IncorrectOperationException;
import org.jetbrains.annotations.NonNls;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.Icon;

public final class JSNamespaceDeclarationImpl extends JSStubbedStatementImpl<JSNamespaceDeclarationStub> implements JSNamespaceDeclaration {

  /**
   * Returns ActionScript for the elements of decompiled SWF files too. The language of such a file is not a JavaScript dialect.
   */
  @Override
  public @NotNull Language getLanguage() {
    return FlexSupportLoader.ECMA_SCRIPT_L4;
  }

  public JSNamespaceDeclarationImpl(final ASTNode node) {
    super(node);
  }

  public JSNamespaceDeclarationImpl(final JSNamespaceDeclarationStub node) {
    super(node, ActionScriptElementTypes.NAMESPACE_DECLARATION);
  }

  @Override
  public void accept(@NotNull PsiElementVisitor visitor) {
    if (visitor instanceof ActionScriptElementVisitor) {
      ((ActionScriptElementVisitor)visitor).visitJSNamespaceDeclaration(this);
    }
    else if (visitor instanceof JSElementVisitor) {
      ((JSElementVisitor)visitor).visitJSStatement(this);
    }
    else {
      visitor.visitElement(this);
    }
  }

  @Override
  public JSAttributeList getAttributeList() {
    return ActionScriptTokenSets.getAttributeList(this);
  }

  @Override
  public PsiElement setName(@NonNls @NotNull String newName) throws IncorrectOperationException {
    final String oldName = getName();
    if (newName.equals(oldName)) return this;

    getNode().replaceChild(findNameIdentifier(), JSChangeUtil.createExpressionFromText(getProject(), newName));

    ActionScriptPsiImplUtil.updateFileName(this, newName, oldName);
    return this;
  }

  @Override
  public String getName() {
    final JSNamespaceDeclarationStub stub = getGreenStub();
    if (stub != null) return stub.getName();
    final ASTNode node = findNameIdentifier();
    return node != null ? node.getText() : null;
  }

  @Override
  public int getTextOffset() {
    final ASTNode node = findNameIdentifier();
    return node == null ? super.getTextOffset() : node.getStartOffset();
  }

  @Override
  public ASTNode findNameIdentifier() {
    return getNode().findChildByType(JSElementTypes.REFERENCE_EXPRESSION);
  }

  @Override
  public String getQualifiedName() {
    return JSPsiImplUtils.buildQualifiedNameFromNamespaceAndName(this);
  }

  @Override
  public @Nullable JSQualifiedName getNamespace() {
    final JSNamespaceDeclarationStub stub = getGreenStub();
    if (stub != null) return stub.getNamespace();

    return ActionScriptPsiImplUtil.getNamespace(this);
  }

  @Override
  public boolean isNamespaceExplicitlyDeclared() {
    return true;
  }

  @Override
  public PsiElement getNameIdentifier() {
    final ASTNode node = findNameIdentifier();
    return node != null ? node.getPsi() : null;
  }

  @Override
  public String getInitialValueString() {
    final JSNamespaceDeclarationStub stub = getGreenStub();
    if (stub != null) return stub.getInitialValueString();
    final ASTNode initializerNode = getInitializerNode();

    if (initializerNode != null) {
      IElementType nodeType = initializerNode.getElementType();
      if (nodeType == JSTokenTypes.PUBLIC_KEYWORD) {
        return "";
      }
      else {
        return initializerNode.getText(); // TODO: node can be namespace ref
      }
    }
    return null;
  }

  @Override
  public PsiElement getInitializer() {
    final ASTNode initializerNode = getInitializerNode();
    return initializerNode != null ? initializerNode.getPsi() : null;
  }

  private ASTNode getInitializerNode() {
    final ASTNode anchor = getNode().findChildByType(JSTokenTypes.EQ);

    if (anchor != null) {
      ASTNode node = anchor.getTreeNext();

      if (node != null && node.getElementType() == JSTokenTypes.WHITE_SPACE) {
        node = node.getTreeNext();
      }

      if (node != null) {
        return node;
      }
    }
    return null;
  }

  @Override
  public boolean isDeprecated() {
    return false;
  }

  @Override
  public boolean processDeclarations(final @NotNull PsiScopeProcessor processor,
                                     final @NotNull ResolveState state,
                                     final PsiElement lastParent,
                                     final @NotNull PsiElement place) {
    if (!Boolean.TRUE.equals(state.get(XmlBackedJSClass.PROCESS_XML_BACKED_CLASS_MEMBERS_HINT)) &&
        ActionScriptResolveUtil.weShouldSkipResolveBecauseOfImplicitClass(this)) {
      return true;
    }
    return processor.execute(this, state);
  }

  @Override
  public Icon getIcon(int flags) {
    final JSAttributeList attributeList = getAttributeList();
    final JSAttributeList.AccessType type =
      attributeList != null ? attributeList.getAccessType() : JSAttributeList.AccessType.PACKAGE_LOCAL;
    Icon icon =
      blendModifierFlags(IconManager.getInstance().getPlatformIcon(PlatformIcons.Class), attributeList, true, flags);

    return iconWithVisibilityIfNeeded(flags, icon, type.getIcon());
  }

  @Override
  public @NotNull JSAttributeList.AccessType getAccessType() {
    final JSAttributeList list = getAttributeList();
    return list != null ? list.getAccessType() : JSAttributeList.AccessType.PACKAGE_LOCAL;
  }

  @Override
  public @NotNull JSContext getJSContext() {
    return JSContext.UNKNOWN;
  }

  @Override
  public @NotNull JSNamespace getJSNamespace() {
    return JSNamedTypeFactory.buildJSNamespace(this);
  }
}
