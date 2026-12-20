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

import com.intellij.lang.javascript.psi.JSFile;
import com.intellij.openapi.util.Key;
import com.intellij.psi.scope.PsiScopeProcessor;
import com.intellij.psi.xml.XmlTag;

/**
 * Marker interface for classes that are backed by .xml files (such as .mxml in the case of Flash).
 * ActionScript specific.
 */
public interface XmlBackedJSClass extends JSClass {
  Key<Boolean> PROCESS_XML_BACKED_CLASS_MEMBERS_HINT = Key.create("requesting to process members");

  boolean processOuterDeclarations(PsiScopeProcessor processor);

  interface InjectedFileVisitor {
    void visit(XmlTag rootTag, JSFile file);
  }

  void visitInjectedFiles(InjectedFileVisitor visitor);
}
