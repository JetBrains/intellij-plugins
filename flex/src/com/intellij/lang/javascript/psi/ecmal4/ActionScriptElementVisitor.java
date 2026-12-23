package com.intellij.lang.javascript.psi.ecmal4;

import com.intellij.lang.javascript.psi.JSElementVisitor;
import org.jetbrains.annotations.NotNull;

/**
 * The visit methods of the ActionScript PSI that is not in the JavaScript plugin.
 * A {@link JSElementVisitor} implements this interface to visit such elements.
 */
public interface ActionScriptElementVisitor {
  default void visitJSPackageStatement(@NotNull JSPackageStatement packageStatement) {
    if (this instanceof JSElementVisitor visitor) visitor.visitJSStatement(packageStatement);
  }

  default void visitJSImportStatement(@NotNull JSImportStatement importStatement) {
    if (this instanceof JSElementVisitor visitor) visitor.visitJSStatement(importStatement);
  }

  default void visitJSUseNamespaceDirective(@NotNull JSUseNamespaceDirective useNamespaceDirective) {
    if (this instanceof JSElementVisitor visitor) visitor.visitJSStatement(useNamespaceDirective);
  }

  default void visitJSNamespaceDeclaration(@NotNull JSNamespaceDeclaration namespaceDeclaration) {
    if (this instanceof JSElementVisitor visitor) visitor.visitJSStatement(namespaceDeclaration);
  }

  default void visitJSIncludeDirective(@NotNull JSIncludeDirective includeDirective) {
    if (this instanceof JSElementVisitor visitor) visitor.visitJSStatement(includeDirective);
  }

  default void visitJSGenericSignature(@NotNull JSGenericSignature signature) {
    if (this instanceof JSElementVisitor visitor) visitor.visitJSElement(signature);
  }

  default void visitJSAttribute(@NotNull JSAttribute attribute) {
    if (this instanceof JSElementVisitor visitor) visitor.visitJSElement(attribute);
  }

  default void visitJSAttributeNameValuePair(@NotNull JSAttributeNameValuePair attributeNameValuePair) {
    if (this instanceof JSElementVisitor visitor) visitor.visitJSElement(attributeNameValuePair);
  }
}
