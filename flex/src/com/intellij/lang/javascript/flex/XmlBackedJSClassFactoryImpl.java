package com.intellij.lang.javascript.flex;

import com.intellij.lang.javascript.psi.ecmal4.XmlBackedJSClass;
import com.intellij.lang.javascript.psi.ecmal4.XmlBackedJSClassFactory;
import com.intellij.lang.javascript.psi.ecmal4.XmlBackedJSClassProvider;
import com.intellij.psi.util.CachedValuesManager;
import com.intellij.psi.xml.XmlTag;

public final class XmlBackedJSClassFactoryImpl extends XmlBackedJSClassFactory {

  @Override
  public XmlBackedJSClass getXmlBackedClass(XmlTag tag) {
    for (XmlBackedJSClassProvider provider : XmlBackedJSClassProvider.EP_NAME.getExtensionList()) {
      if (provider.canCreateClassFromTag(tag)) {
        return createArtificialPsi(provider.getClassOwnerTag(tag));
      }
    }
    return createArtificialPsi(tag);
  }

  private static XmlBackedJSClass createArtificialPsi(XmlTag tag) {
    return CachedValuesManager.getProjectPsiDependentCache(tag, t -> {
      for (XmlBackedJSClassProvider provider : XmlBackedJSClassProvider.EP_NAME.getExtensionList()) {
        XmlBackedJSClass jsClass = provider.createClassFromTag(t);
        if (jsClass != null) {
          return jsClass;
        }
      }
      return null;
    });
  }
}
