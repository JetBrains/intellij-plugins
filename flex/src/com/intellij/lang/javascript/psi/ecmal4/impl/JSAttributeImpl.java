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

import com.intellij.codeInsight.daemon.EmptyResolveMessageProvider;
import com.intellij.javaee.ExternalResourceManager;
import com.intellij.lang.ASTNode;
import com.intellij.lang.actionscript.ActionScriptElementTypes;
import com.intellij.lang.javascript.JSKeywordSets;
import com.intellij.lang.javascript.JavaScriptBundle;
import com.intellij.lang.javascript.psi.JSElementVisitor;
import com.intellij.lang.javascript.psi.ecmal4.ActionScriptElementVisitor;
import com.intellij.lang.javascript.psi.ecmal4.JSAttribute;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeNameValuePair;
import com.intellij.lang.javascript.psi.impl.JSStubElementImpl;
import com.intellij.lang.javascript.psi.stubs.JSAttributeStub;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.util.TextRange;
import com.intellij.openapi.vfs.VfsUtilCore;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.openapi.vfs.VirtualFileManager;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiElementVisitor;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiReference;
import com.intellij.psi.impl.source.resolve.reference.ReferenceProvidersRegistry;
import com.intellij.psi.meta.PsiMetaData;
import com.intellij.psi.xml.XmlDocument;
import com.intellij.psi.xml.XmlFile;
import com.intellij.util.ArrayUtil;
import com.intellij.util.ArrayUtilRt;
import com.intellij.util.IncorrectOperationException;
import com.intellij.xml.XmlElementDescriptor;
import com.intellij.xml.impl.dtd.XmlNSDescriptorImpl;
import org.jetbrains.annotations.NonNls;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * @author Maxim.Mossienko
 */
public final class JSAttributeImpl extends JSStubElementImpl<JSAttributeStub> implements JSAttribute {
  public static final String URN_FLEX_META = "urn:Flex:Meta";

  public JSAttributeImpl(final ASTNode node) {
    super(node);
  }

  public JSAttributeImpl(final JSAttributeStub node) {
    super(node, ActionScriptElementTypes.ATTRIBUTE);
  }

  @Override
  public PsiElement getNameIdentifier() {
    ASTNode node = findNameIdentifier();
    return node != null ? node.getPsi() : null;
  }

  @Override
  public @Nullable ASTNode findNameIdentifier() {
    return getNode().findChildByType(JSKeywordSets.IDENTIFIER_TOKENS_SET);
  }

  @Override
  public void accept(@NotNull PsiElementVisitor visitor) {
    if (visitor instanceof ActionScriptElementVisitor actionScriptVisitor) {
      actionScriptVisitor.visitJSAttribute(this);
    }
    else if (visitor instanceof JSElementVisitor jsVisitor) {
      jsVisitor.visitJSElement(this);
    }
    else {
      visitor.visitElement(this);
    }
  }

  @Override
  public String getName() {
    final JSAttributeStub attributeStub = getGreenStub();
    if (attributeStub != null) return attributeStub.getName();
    final PsiElement nameIdentifier = getNameIdentifier();
    return nameIdentifier != null ? nameIdentifier.getText() : null;
  }

  @Override
  public PsiElement setName(final @NonNls @NotNull String name) throws IncorrectOperationException {
    throw new IncorrectOperationException();
  }

  @Override
  public JSAttributeNameValuePair[] getValues() {
    return getStubOrPsiChildren(ActionScriptElementTypes.ATTRIBUTE_NAME_VALUE_PAIR, JSAttributeNameValuePair[]::new);
  }

  @Override
  public JSAttributeNameValuePair getValueByName(final String name) {
    for (JSAttributeNameValuePair p : getValues()) {
      final String pName = p.getName();

      if ((name != null && name.equals(pName)) || (name == null && pName == null)) {
        return p;
      }
    }
    return null;
  }

  @Override
  public PsiReference getReference() {
    PsiReference[] references = getReferences();
    return references.length > 0 ? references[0]:null;
  }

  @Override
  public PsiReference @NotNull [] getReferences() {
    return ReferenceProvidersRegistry.getReferencesFromProviders(this);
  }

  @Override
  public void clearCaches() {
    super.clearCaches();
  }

  public XmlElementDescriptor getBackedDescriptor() {
    PsiReference parentNameRef = getReference();

    if (parentNameRef instanceof AttrNameReference) {
      return ((AttrNameReference)parentNameRef).getElementDescriptor();
    }
    return null;
  }

  public static final class AttrNameReference implements PsiReference, EmptyResolveMessageProvider {
    private final TextRange myRange;
    private final JSAttribute myElement;

    public AttrNameReference(JSAttribute elt, final TextRange range) {
      myElement = elt;
      myRange = range;
    }

    @Override
    public @NotNull PsiElement getElement() {
      return myElement;
    }

    @Override
    public @NotNull TextRange getRangeInElement() {
      return myRange;
    }

    @Override
    public PsiElement resolve() {
      XmlElementDescriptor descriptor = getElementDescriptor();
      if (descriptor != null) return descriptor.getDeclaration();

      final String s = getCanonicalText();
      return ArrayUtil.indexOf(getVariants(), s) >= 0 ? myElement : null;
    }

    @Override
    public @NotNull String getCanonicalText() {
      return myElement.getName();
    }

    @Override
    public PsiElement handleElementRename(final @NotNull String newElementName) throws IncorrectOperationException {
      return null;
    }

    @Override
    public PsiElement bindToElement(final @NotNull PsiElement element) throws IncorrectOperationException {
      return null;
    }

    @Override
    public boolean isReferenceTo(final @NotNull PsiElement element) {
      if (element instanceof JSAttribute) {
        final String name = getCanonicalText();
        return name.equals(((JSAttribute)element).getName());
      }
      return false;
    }

    @Override
    public Object @NotNull [] getVariants() {
      final XmlNSDescriptorImpl descriptor = getNsDescriptor();
      if (descriptor != null) {
        return descriptor.getRootElementsDescriptors(null);
      }

      return ArrayUtilRt.EMPTY_OBJECT_ARRAY;
    }

    XmlElementDescriptor getElementDescriptor() {
      XmlNSDescriptorImpl nsDescriptor = getNsDescriptor();
      if (nsDescriptor != null) return nsDescriptor.getElementDescriptor(getCanonicalText());
      return null;
    }

    private XmlNSDescriptorImpl getNsDescriptor() {
      PsiFile containingFile = myElement.getContainingFile();
      String s = ExternalResourceManager.getInstance().getResourceLocation(URN_FLEX_META, containingFile.getProject());
      VirtualFile relativeFile = VfsUtilCore.findRelativeFile(s, containingFile.getOriginalFile().getVirtualFile());
      if (relativeFile == null && ApplicationManager.getApplication().isUnitTestMode()) {
        relativeFile = VirtualFileManager.getInstance().findFileByUrl("temp://" + s);
      }
      if (relativeFile == null) return null;
      PsiFile file = containingFile.getManager().findFile(relativeFile);
      if (!(file instanceof XmlFile)) return null;

      XmlDocument document = ((XmlFile)file).getDocument();
      if (document == null) return null;
      PsiMetaData metaData = document.getMetaData();
      if (metaData instanceof XmlNSDescriptorImpl) return (XmlNSDescriptorImpl)metaData;
      return null;
    }

    @Override
    public boolean isSoft() {
      return true;
    }

    @Override
    public @NotNull String getUnresolvedMessagePattern() {
      return JavaScriptBundle.message("javascript.unknown.metadata.tag");
    }
  }
}
