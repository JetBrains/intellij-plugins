package com.intellij.lang.javascript.psi.stubs;

import com.intellij.lang.javascript.psi.ecmal4.JSNamespaceDeclaration;

/**
 * @author Maxim.Mossienko
 */
public interface JSNamespaceDeclarationStub extends JSStubElement<JSNamespaceDeclaration>, JSQualifiedStub<JSNamespaceDeclaration> {
  String getInitialValueString();
}
