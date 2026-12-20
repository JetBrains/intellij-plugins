/*
 * Copyright 2000-2013 JetBrains s.r.o.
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
package com.intellij.lang.javascript.psi.ecmal4;

import com.intellij.openapi.extensions.ExtensionPointName;
import com.intellij.psi.xml.XmlFile;
import com.intellij.psi.xml.XmlTag;

import java.util.Collection;
import java.util.Collections;

public abstract class XmlBackedJSClassProvider {
  public static final ExtensionPointName<XmlBackedJSClassProvider> EP_NAME = ExtensionPointName.create("JavaScript.xmlBackedClassProvider");

  public static XmlBackedJSClassProvider forFile(XmlFile file) {
    for (XmlBackedJSClassProvider provider : EP_NAME.getExtensionList()) {
      if (provider.hasJSClass(file)) {
        return provider;
      }
    }
    return null;
  }

  /**
   * Returns true if the specified XML file contains embedded JavaScript that needs to be indexed.
   *
   * @param file the XML file to check for embedded JS.
   * @return true if the XML file contains embedded JS, false otherwise.
   */
  public abstract boolean hasJSClass(XmlFile file);

  /**
   * Returns true if the specified XML tag contains embedded JavaScript.
   *
   * @param tag the tag that may contain embedded JS.
   * @return true if the tag contains embedded JS, false otherwise.
   */
  public abstract boolean isScriptTag(XmlTag tag);

  public boolean canCreateClassFromTag(XmlTag tag) {
    return false;
  }

  public XmlTag getClassOwnerTag(XmlTag tag) {
    return tag;
  }

  public XmlBackedJSClass createClassFromTag(XmlTag tag) {
    return null;
  }

  public Collection<? extends JSClass> getChildClasses(XmlFile file) {
    return Collections.emptyList();
  }
}
