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
import com.intellij.lang.actionscript.psi.ActionScriptPsiImplUtil;
import com.intellij.lang.actionscript.psi.ActionScriptUseScopeProvider;
import com.intellij.lang.actionscript.psi.impl.ActionScriptFunctionImpl;
import com.intellij.lang.javascript.JSTokenTypes;
import com.intellij.lang.javascript.documentation.JSDocumentationUtils;
import com.intellij.lang.javascript.flex.FlexSupportLoader;
import com.intellij.lang.javascript.psi.JSFile;
import com.intellij.lang.javascript.psi.JSQualifiedName;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.XmlBackedJSClass;
import com.intellij.lang.javascript.psi.impl.JSPsiImplUtils;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.stubs.JSClassStub;
import com.intellij.psi.PsiElement;
import com.intellij.psi.ResolveState;
import com.intellij.psi.codeStyle.CodeStyleManager;
import com.intellij.psi.scope.PsiScopeProcessor;
import com.intellij.psi.search.SearchScope;
import com.intellij.util.IncorrectOperationException;
import icons.JavaScriptPsiIcons;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.Icon;

/**
 * @author Maxim.Mossienko
 */
public class ActionScriptClassImpl extends ActionScriptClassBase<JSClassStub<JSClass>> {

  /**
   * Returns ActionScript for the elements of decompiled SWF files too. The language of such a file is not a JavaScript dialect.
   */
  @Override
  public @NotNull Language getLanguage() {
    return FlexSupportLoader.ECMA_SCRIPT_L4;
  }

  // Used in StructureViewTestUtil via reflection
  @SuppressWarnings("UnusedDeclaration")
  public static final Icon CLASS_ICON = JavaScriptPsiIcons.Classes.ActionScriptClass;
  @SuppressWarnings("UnusedDeclaration")
  public static final Icon INTERFACE_ICON = JavaScriptPsiIcons.Classes.ActionScriptInterface;

  public ActionScriptClassImpl(final ASTNode node) {
    super(node);
  }

  public ActionScriptClassImpl(final JSClassStub<JSClass> stub) {
    super(stub, ActionScriptElementTypes.ACTIONSCRIPT_CLASS);
  }

  @Override
  public boolean isInterface() {
    final JSClassStub classStub = getGreenStub();
    if (classStub != null) {
      return classStub.isInterface();
    }
    return getNode().findChildByType(JSTokenTypes.INTERFACE_KEYWORD) != null;
  }

  @Override
  public boolean isDeprecated() {
    if (ActionScriptPsiImplUtil.isDeprecatedFromAttribute(this)) return true;
    final JSClassStub stub = getGreenStub();
    if (stub != null) return stub.isDeprecated();
    return JSDocumentationUtils.calculateDeprecated(this);
  }

  @Override
  public boolean processDeclarations(final @NotNull PsiScopeProcessor processor,
                                     final @NotNull ResolveState substitutor,
                                     final PsiElement lastParent,
                                     final @NotNull PsiElement place) {
    boolean b = super.processDeclarations(processor, substitutor, lastParent, place);

    if (b && lastParent != null && lastParent.getParent() == this && getParent() instanceof JSFile) {
      b = ActionScriptResolveUtil.tryResolveImports(processor, this, place);
    }
    return b;
  }

  @Override
  public PsiElement addAfter(final @NotNull PsiElement element, PsiElement anchor) throws IncorrectOperationException {
    if (anchor == null) {
      ASTNode node = getNode().findChildByType(JSTokenTypes.RBRACE);
      if (node != null) {
        PsiElement psiElement = super.addAfter(element, node.getTreePrev().getPsi());
        CodeStyleManager.getInstance(getProject()).reformatNewlyAddedElement(getNode(), psiElement.getNode());
        return psiElement;
      }
    }

    final PsiElement psiElement = super.addAfter(element, anchor);
    CodeStyleManager.getInstance(getProject()).reformatNewlyAddedElement(getNode(), psiElement.getNode());
    return psiElement;
  }

  @Override
  public PsiElement addBefore(final @NotNull PsiElement element, final PsiElement anchor) throws IncorrectOperationException {
    final PsiElement superElement = super.addBefore(element, anchor);
    CodeStyleManager.getInstance(getProject()).reformatNewlyAddedElement(getNode(), superElement.getNode());
    return superElement;
  }

  @Override
  public boolean isEquivalentTo(PsiElement another) {
    return super.isEquivalentTo(another) ||
           (another instanceof JSFile &&
            ((JSFile)another).getVirtualFile().getNameWithoutExtension().equals(getName()) &&
            another == getParent().getParent()
           ) ||
           JSPsiImplUtils.isTheSameClass(another, this)
      ;
  }

  @Override
  public @NotNull PsiElement getNavigationElement() {
    PsiElement element = ActionScriptPsiImplUtil.findTopLevelNavigatableElement(this);
    // the source of a library class can be an MXML file
    return element instanceof XmlBackedJSClass ? element.getNavigationElement() : element;
  }

  @Override
  public @NotNull SearchScope getUseScope() {
    return ActionScriptUseScopeProvider.findUseScope(this);
  }

  @Override
  public @Nullable JSQualifiedName getNamespace() {
    final JSClassStub<JSClass> stub = getGreenStub();
    if (stub != null) return stub.getNamespace();

    JSQualifiedName nsFromName = ActionScriptFunctionImpl.getNamespaceFromReferenceName(this);
    return nsFromName != null ? nsFromName : super.getNamespace();
  }
}
