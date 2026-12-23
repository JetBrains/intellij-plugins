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
import com.intellij.lang.ASTNode;
import com.intellij.lang.actionscript.ActionScriptElementTypes;
import com.intellij.lang.javascript.JSKeywordSets;
import com.intellij.lang.javascript.JSTokenTypes;
import com.intellij.lang.javascript.JavaScriptBundle;
import com.intellij.lang.javascript.psi.JSElementVisitor;
import com.intellij.lang.javascript.psi.ecmal4.ActionScriptElementVisitor;
import com.intellij.lang.javascript.psi.ecmal4.JSAttribute;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeNameValuePair;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.impl.JSStubElementImpl;
import com.intellij.lang.javascript.psi.stubs.JSAttributeNameValuePairStub;
import com.intellij.navigation.ItemPresentation;
import com.intellij.openapi.util.TextRange;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiElementVisitor;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiReference;
import com.intellij.psi.impl.source.resolve.reference.ReferenceProvidersRegistry;
import com.intellij.psi.tree.TokenSet;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.util.ArrayUtil;
import com.intellij.util.ArrayUtilRt;
import com.intellij.util.IncorrectOperationException;
import com.intellij.xml.XmlAttributeDescriptor;
import com.intellij.xml.XmlElementDescriptor;
import org.jetbrains.annotations.NonNls;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.Icon;
import java.util.Objects;

/**
 * @author Maxim.Mossienko
 */
public final class JSAttributeNameValuePairImpl extends JSStubElementImpl<JSAttributeNameValuePairStub>
  implements JSAttributeNameValuePair {

  public static final TokenSet IDENTIFIER_TOKENS_SET =
    TokenSet.orSet(JSKeywordSets.IDENTIFIER_TOKENS_SET, TokenSet.create(JSTokenTypes.DEFAULT_KEYWORD));

  public JSAttributeNameValuePairImpl(final ASTNode node) {
    super(node);
  }

  public JSAttributeNameValuePairImpl(final JSAttributeNameValuePairStub node) {
    super(node, ActionScriptElementTypes.ATTRIBUTE_NAME_VALUE_PAIR);
  }

  public static boolean areEquivalent(@NotNull JSAttributeNameValuePair pair1, @NotNull JSAttributeNameValuePair pair2) {
    return Objects.equals(pair1.getName(), pair2.getName()) && Objects.equals(pair1.getSimpleValue(), pair2.getSimpleValue());
  }

  @Override
  public @NotNull PsiElement getNavigationElement() {
    PsiElement parent = getParent();
    if (parent instanceof JSAttribute) {
      PsiElement parentNavElement = parent.getNavigationElement();
      if (parentNavElement != parent) {
        assert parentNavElement instanceof JSAttribute;
        for (JSAttributeNameValuePair pair : ((JSAttribute)parentNavElement).getValues()) {
          if (areEquivalent(this, pair)) return pair;
        }
      }
    }
    return super.getNavigationElement();
  }

  @Override
  public void accept(@NotNull PsiElementVisitor visitor) {
    if (visitor instanceof ActionScriptElementVisitor actionScriptVisitor) {
      actionScriptVisitor.visitJSAttributeNameValuePair(this);
    }
    else if (visitor instanceof JSElementVisitor jsVisitor) {
      jsVisitor.visitJSElement(this);
    }
    else {
      visitor.visitElement(this);
    }
  }

  @Override
  public ItemPresentation getPresentation() {
    final String value = getSimpleValue();
    if (value == null || !"name".equals(getName())) {
      return super.getPresentation();
    }
    final PsiFile file = getContainingFile();
    JSClass jsClass = PsiTreeUtil.getParentOfType(this, JSClass.class);
    final String qName = jsClass != null ? jsClass.getQualifiedName() : null;
    return new ItemPresentation() {
      @Override
      public String getPresentableText() {
        return value;
      }

      @Override
      public String getLocationString() {
        return qName != null ? qName : file.getName();
      }

      @Override
      public Icon getIcon(boolean open) {
        return JSAttributeNameValuePairImpl.this.getIcon(0);
      }
    };
  }

  @Override
  public String getName() {
    final JSAttributeNameValuePairStub stub = getGreenStub();
    if (stub != null) return stub.getName();
    final PsiElement nameIdentifier = getNameIdentifier();
    return nameIdentifier != null ? nameIdentifier.getText() : null;
  }

  @Override
  public PsiElement setName(final @NonNls @NotNull String name) throws IncorrectOperationException {
    throw new IncorrectOperationException();
  }

  @Override
  public @Nullable ASTNode getValueNode() {
    return findValueNode();
  }

  @Override
  public @Nullable String getSimpleValue() {
    final JSAttributeNameValuePairStub stub = getGreenStub();
    if (stub != null) return stub.getValue();
    final ASTNode expression = findValueNode();
    return expression != null ? StringUtil.stripQuotesAroundValue(expression.getText()) : null;
  }

  public @Nullable ASTNode findValueNode() {
    ASTNode node = getNode();
    ASTNode valueNode = node.findChildByType(JSTokenTypes.STRING_LITERAL);

    if (valueNode == null) {
      valueNode = node.findChildByType(JSTokenTypes.SINGLE_QUOTE_STRING_LITERAL);
    }

    if (valueNode == null) {
      final ASTNode eqNode = node.findChildByType(JSTokenTypes.EQ);
      ASTNode next = eqNode == null ? null : eqNode.getTreeNext();

      while (next != null && next.getElementType() == JSTokenTypes.WHITE_SPACE) {
        next = next.getTreeNext();
      }

      valueNode = next;
    }

    return valueNode;
  }

  @Override
  public PsiReference @NotNull [] getReferences() {
    PsiReference nameRef = null;
    final ASTNode node = getNode().findChildByType(IDENTIFIER_TOKENS_SET);
    if (node != null) {
      nameRef = new NameReference(node);
    }
    PsiReference[] valueRefs = ReferenceProvidersRegistry.getReferencesFromProviders(this);
    if (nameRef != null) return ArrayUtil.append(valueRefs, nameRef, PsiReference.class);
    return valueRefs;
  }

  @Override
  public @Nullable ASTNode findNameIdentifier() {
    return getNode().findChildByType(IDENTIFIER_TOKENS_SET);
  }

  @Override
  public PsiElement getNameIdentifier() {
    ASTNode node = findNameIdentifier();
    return node != null ? node.getPsi() : null;
  }

  private final class NameReference implements PsiReference, EmptyResolveMessageProvider {
    private final ASTNode myNode;

    NameReference(ASTNode node) {
      myNode = node;
    }

    @Override
    public @NotNull PsiElement getElement() {
      return JSAttributeNameValuePairImpl.this;
    }

    @Override
    public @NotNull TextRange getRangeInElement() {
      int offset = myNode.getStartOffset() - getTextOffset();
      return new TextRange(offset, offset + myNode.getTextLength());
    }

    @Override
    public PsiElement resolve() {
      final String attributeName = getCanonicalText();
      if (DEFAULT.equals(attributeName)) return null;

      XmlElementDescriptor descriptor = ((JSAttributeImpl)getParent()).getBackedDescriptor();
      if (descriptor != null) {
        XmlAttributeDescriptor attributeDescriptor = descriptor.getAttributeDescriptor(attributeName, null);
        if (attributeDescriptor != null) return attributeDescriptor.getDeclaration();
      }
      else {
        return getElement(); // do not complain in addition to not knowing parent
      }
      return null;
    }

    @Override
    public @NotNull String getCanonicalText() {
      return myNode.getText();
    }

    @Override
    public PsiElement handleElementRename(@NotNull String newElementName) throws IncorrectOperationException {
      throw new IncorrectOperationException();
    }

    @Override
    public PsiElement bindToElement(@NotNull PsiElement element) throws IncorrectOperationException {
      throw new IncorrectOperationException();
    }

    @Override
    public boolean isReferenceTo(@NotNull PsiElement element) {
      return getElement().getManager().areElementsEquivalent(resolve(), element);
    }

    @Override
    public Object @NotNull [] getVariants() {
      XmlElementDescriptor elementDescriptor = ((JSAttributeImpl)getParent()).getBackedDescriptor();
      if (elementDescriptor != null) {
        final XmlAttributeDescriptor[] descriptors = elementDescriptor.getAttributesDescriptors(null);
        for (int i = 0; i < descriptors.length; i++) {
          if (DEFAULT.equals(descriptors[i].getName())) {
            return ArrayUtil.remove(descriptors, i);
          }
        }
        return descriptors;
      }
      return ArrayUtilRt.EMPTY_OBJECT_ARRAY;
    }

    @Override
    public boolean isSoft() {
      return false;
    }

    @Override
    public @NotNull String getUnresolvedMessagePattern() {
      return JavaScriptBundle.message("javascript.unknown.metadata.attribute");
    }
  }
}
