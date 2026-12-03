package com.intellij.lang.javascript.psi.e4x.impl;

import com.intellij.psi.PsiElement;
import com.intellij.psi.xml.XmlAttribute;
import com.intellij.psi.xml.XmlTag;
import com.intellij.xml.XmlAttributeDescriptor;
import com.intellij.xml.XmlElementDescriptor;
import com.intellij.xml.XmlElementsGroup;
import com.intellij.xml.XmlNSDescriptor;
import com.intellij.xml.impl.schema.AnyXmlAttributeDescriptor;
import org.jetbrains.annotations.Nullable;

// It's pretty much similar to com.intellij.xml.impl.schema.AnyXmlElementDescriptor, but we can't use that class because
// we need 'false' to be returned by com.intellij.codeInspection.htmlInspections.HtmlUnknownTagInspectionBase.isAbstractDescriptor().
public final class ActionScriptXmlElementDescriptor implements XmlElementDescriptor {

  public static final ActionScriptXmlElementDescriptor INSTANCE = new ActionScriptXmlElementDescriptor();

  private ActionScriptXmlElementDescriptor() {
  }

  @Override
  public @Nullable XmlNSDescriptor getNSDescriptor() {
    return null;
  }

  @Override
  public XmlElementsGroup getTopGroup() {
    return null;
  }

  @Override
  public PsiElement getDeclaration() {
    return null;
  }

  @Override
  public String getName(PsiElement context) {
    return getName();
  }

  @Override
  public String getName() {
    return null;
  }

  @Override
  public void init(PsiElement element) {
  }

  @Override
  public String getQualifiedName() {
    return null;
  }

  @Override
  public String getDefaultName() {
    return null;
  }

  @Override
  public XmlElementDescriptor[] getElementsDescriptors(XmlTag context) {
    return EMPTY_ARRAY;
  }

  @Override
  public XmlElementDescriptor getElementDescriptor(XmlTag tag, XmlTag contextTag) {
    return new ActionScriptXmlElementDescriptor();
  }

  @Override
  public XmlAttributeDescriptor[] getAttributesDescriptors(final XmlTag context) {
    return XmlAttributeDescriptor.EMPTY;
  }

  @Override
  public XmlAttributeDescriptor getAttributeDescriptor(final String attributeName, final XmlTag context) {
    return new AnyXmlAttributeDescriptor(attributeName);
  }

  @Override
  public XmlAttributeDescriptor getAttributeDescriptor(XmlAttribute attr) {
    return new AnyXmlAttributeDescriptor(attr.getName());
  }

  @Override
  public int getContentType() {
    return CONTENT_TYPE_UNKNOWN;
  }

  @Override
  public String getDefaultValue() {
    return null;
  }
}
