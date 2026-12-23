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
import com.intellij.lang.javascript.psi.JSFile;
import com.intellij.lang.javascript.psi.JSNamespace;
import com.intellij.lang.javascript.psi.JSQualifiedName;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.JSSourceElement;
import com.intellij.lang.javascript.psi.ecmal4.ActionScriptElementVisitor;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSImportStatement;
import com.intellij.lang.javascript.psi.ecmal4.JSPackageStatement;
import com.intellij.lang.javascript.psi.impl.JSChangeUtil;
import com.intellij.lang.javascript.psi.impl.JSPsiImplUtils;
import com.intellij.lang.javascript.psi.impl.JSStubbedStatementImpl;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.ActionScriptScopeNamesCache;
import com.intellij.lang.javascript.psi.resolve.JSResolveProcessorEx;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.lang.javascript.psi.resolve.ResolveProcessor;
import com.intellij.lang.javascript.psi.stubs.JSPackageStatementStub;
import com.intellij.lang.javascript.psi.types.JSContext;
import com.intellij.lang.javascript.psi.types.JSNamedTypeFactory;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiElementVisitor;
import com.intellij.psi.PsiWhiteSpace;
import com.intellij.psi.ResolveState;
import com.intellij.psi.codeStyle.CodeStyleManager;
import com.intellij.psi.scope.PsiScopeProcessor;
import com.intellij.psi.tree.TokenSet;
import com.intellij.util.ArrayFactory;
import com.intellij.util.IncorrectOperationException;
import org.jetbrains.annotations.NonNls;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;

/**
 * @author Maxim.Mossienko
 */
public final class JSPackageStatementImpl extends JSStubbedStatementImpl<JSPackageStatementStub>
  implements JSPackageStatement {

  /**
   * Returns ActionScript for the elements of decompiled SWF files too. The language of such a file is not a JavaScript dialect.
   */
  @Override
  public @NotNull Language getLanguage() {
    return FlexSupportLoader.ECMA_SCRIPT_L4;
  }

  public JSPackageStatementImpl(final ASTNode node) {
    super(node);
  }

  public JSPackageStatementImpl(final JSPackageStatementStub stub) {
    super(stub, ActionScriptElementTypes.PACKAGE_STATEMENT);
  }

  @Override
  public <Psi extends PsiElement> Psi @NotNull [] getStubOrPsiChildren(@NotNull TokenSet filter, Psi @NotNull [] array) {
    return super.getStubOrPsiChildren(ActionScriptTokenSets.withActionScriptTypes(filter), array);
  }

  @Override
  public <Psi extends PsiElement> Psi @NotNull [] getStubOrPsiChildren(@NotNull TokenSet filter, @NotNull ArrayFactory<? extends Psi> f) {
    return super.getStubOrPsiChildren(ActionScriptTokenSets.withActionScriptTypes(filter), f);
  }

  @Override
  public void accept(@NotNull PsiElementVisitor visitor) {
    if (visitor instanceof ActionScriptElementVisitor) {
      ((ActionScriptElementVisitor)visitor).visitJSPackageStatement(this);
    }
    else if (visitor instanceof JSElementVisitor) {
      ((JSElementVisitor)visitor).visitJSStatement(this);
    }
    else {
      visitor.visitElement(this);
    }
  }

  @Override
  public String getName() {
    final JSPackageStatementStub stub = getGreenStub();
    if (stub != null) return stub.getName();
    final ASTNode node = findNameIdentifier();
    if (node != null) {
      return ((JSReferenceExpression)node.getPsi()).getReferencedName();
    }
    return "";
  }

  @Override
  public String getQualifiedName() {
    final JSPackageStatementStub stub = getGreenStub();
    if (stub != null) return stub.getQualifiedName();

    final ASTNode node = findNameIdentifier();
    if (node != null) return node.getText();
    return null;
  }

  @Override
  public JSSourceElement[] getStatements() {
    return getStubOrPsiChildren(ActionScriptTokenSets.SOURCE_ELEMENTS, JSSourceElement.ARRAY_FACTORY);
  }

  @Override
  public void setQualifiedName(final String expectedPackageNameFromFile) {
    doChangeName(getProject(), this, expectedPackageNameFromFile);
  }

  @Override
  public PsiElement setName(@NonNls @NotNull String name) throws IncorrectOperationException {
    VirtualFile virtualFile = getContainingFile().getVirtualFile();
    String expectedPackageNameFromFile = JSResolveUtil.getExpectedPackageNameFromFile(virtualFile, getProject());
    if (expectedPackageNameFromFile != null && expectedPackageNameFromFile.equals(getQualifiedName())) {
      try {
        ActionScriptPsiImplUtil.doRenameParentDirectoryIfNeeded(virtualFile, name, this);
      }
      catch (IOException e) {
        throw new IncorrectOperationException(e);
      }
    }

    ASTNode child = findNameIdentifier();
    if (child != null) {
      JSReferenceExpression expr = (JSReferenceExpression)child.getPsi();
      PsiElement element = expr.getReferenceNameElement();
      if (element != null) JSChangeUtil.doIdentifierReplacement(expr, element, name);
    }

    return this;
  }

  @Override
  public ASTNode findNameIdentifier() {
    return getNode().findChildByType(JSElementTypes.REFERENCE_EXPRESSION);
  }

  @Override
  public boolean processDeclarations(final @NotNull PsiScopeProcessor processor, final @NotNull ResolveState substitutor, final PsiElement lastParent,
                                     final @NotNull PsiElement place) {
    ResolveProcessor.ProcessingOptions packageProcessingOptions;

    if (processor instanceof JSResolveProcessorEx processorEx) {
      packageProcessingOptions = processorEx.getProcessingOptions();
    } else {
      packageProcessingOptions = ResolveProcessor.DEFAULT_RESOLVE;
    }

    if (packageProcessingOptions instanceof JSResolveUtil.StructureProcessingOptions && lastParent != null) {
      boolean b = ActionScriptScopeNamesCache.processDeclarationsInScope(this, processor, ResolveState.initial(), lastParent, place);
      if (!b) return false;
    }
    boolean toProcessPackageImports = packageProcessingOptions instanceof JSResolveUtil.StructureProcessingOptions
                                      ? lastParent != null
                                      : lastParent != null && this == lastParent.getParent();
    if (toProcessPackageImports) {
      processor.handleEvent(PsiScopeProcessor.Event.SET_DECLARATION_HOLDER, this);
      return ActionScriptResolveUtil.tryResolveImports(processor, this, place);
    } else {
      return true;
    }
  }

  @Override
  public PsiElement getNameIdentifier() {
    final ASTNode node = findNameIdentifier();
    return node != null ? node.getPsi():null;
  }

  @Override
  public PsiElement addBefore(@NotNull PsiElement element, PsiElement anchor) throws IncorrectOperationException {
    if (JSChangeUtil.isSourceElementOrComment(element)) {
      final PsiElement insertedElement = JSChangeUtil.doAddBefore(this, element, anchor);
      CodeStyleManager.getInstance(getProject()).reformatNewlyAddedElement(getNode(), insertedElement.getNode());
      return insertedElement;
    }
    return super.addBefore(element, anchor);
  }

  @Override
  public PsiElement addAfter(@NotNull PsiElement element, PsiElement anchor) throws IncorrectOperationException {
    if (JSChangeUtil.isSourceElementOrComment(element)) {
      final PsiElement insertedElement = JSChangeUtil.doAddAfter(this, element, anchor);
      CodeStyleManager.getInstance(getProject()).reformatNewlyAddedElement(getNode(), insertedElement.getNode());
      return insertedElement;
    }
    return super.addAfter(element, anchor);
  }

  public static void doChangeName(final Project project, final JSPackageStatement packageStatement, final String expected) {
    if (expected == null) return;
    final ASTNode node = packageStatement.findNameIdentifier();
    final ASTNode parent = packageStatement.getNode();

    if (expected.isEmpty()) {
      if (node != null) {
        final ASTNode treeNext = node.getTreeNext();
        parent.removeChild(node);
        if (treeNext.getPsi() instanceof PsiWhiteSpace) parent.removeChild(treeNext);
      }
    }
    else {
      ASTNode newNode = JSChangeUtil.createExpressionFromText(project, expected);
      if (node != null) {
        parent.replaceChild(node, newNode);
      }
      else {
        ASTNode packageNode = parent.findChildByType(JSTokenTypes.PACKAGE_KEYWORD);
        parent.addChild(newNode, packageNode.getTreeNext());
        // prepend new name with space
        parent.addChild(JSChangeUtil.createJSTreeFromText(project, " "), packageNode.getTreeNext());
      }
    }
  }

  @Override
  public boolean isEquivalentTo(PsiElement another) {
    return JSPackageWrapper.isPackageReferenceOfSomeForm(getQualifiedName(), getProject(), getResolveScope(), another);
  }

  @Override
  public void deleteChildInternal(final @NotNull ASTNode child) {
    final JSSourceElement[] statements = getStatements();
    boolean onlyImportStatementsLeftInPackage = true;

    for (JSSourceElement statement : statements) {
      if (!(statement instanceof JSImportStatement) && statement.getNode() != child) {
        onlyImportStatementsLeftInPackage = false;
        break;
      }
    }

    if (onlyImportStatementsLeftInPackage) {
      final PsiElement parent = getParent();
      if (parent instanceof JSFile) {
        // all out-of-package statements that may be present in *.as file are not accessible from anywhere after the last
        // publicly-visible class/function is deleted, so we can safely remove the whole file
        parent.delete();
        return;
      }
    }

    super.deleteChildInternal(child);
  }

  @Override
  public @Nullable JSQualifiedName getNamespace() {
    return JSPsiImplUtils.buildNamespaceFromQualifiedName(this);
  }

  @Override
  public boolean isNamespaceExplicitlyDeclared() {
    return true;
  }

  @Override
  public @NotNull JSAttributeList.AccessType getAccessType() {
    return JSAttributeList.AccessType.PACKAGE_LOCAL;
  }

  @Override
  public boolean isDeprecated() {
    return false;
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
