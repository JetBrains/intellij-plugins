package com.intellij.lang.javascript.psi.ecmal4;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.psi.xml.XmlDocument;
import com.intellij.psi.xml.XmlFile;
import com.intellij.psi.xml.XmlTag;
import org.jetbrains.annotations.Nullable;

public abstract class XmlBackedJSClassFactory {
  public static XmlBackedJSClassFactory getInstance() {
    return ApplicationManager.getApplication().getService(XmlBackedJSClassFactory.class);
  }

  public static @Nullable XmlBackedJSClass getXmlBackedClass(final XmlFile xmlFile) {
    final XmlTag rootTag = getRootTag(xmlFile);
    return rootTag != null ? getInstance().getXmlBackedClass(rootTag) : null;
  }

  public static @Nullable XmlTag getRootTag(XmlFile xmlFile) {
    final XmlDocument document = xmlFile.getDocument();
    return document != null ? document.getRootTag() : null;
  }

  public abstract XmlBackedJSClass getXmlBackedClass(XmlTag tag);
}
