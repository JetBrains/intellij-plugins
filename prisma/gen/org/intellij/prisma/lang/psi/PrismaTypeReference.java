// This is a generated file. Not intended for manual editing.
package org.intellij.prisma.lang.psi;

import java.util.List;
import org.jetbrains.annotations.*;
import com.intellij.psi.PsiElement;

public interface PrismaTypeReference extends PrismaReferenceElement {

  @Nullable
  PrismaArgumentsList getArgumentsList();

  @Nullable
  PrismaUnsupportedType getUnsupportedType();

  @Nullable
  PsiElement getIdentifier();

  @Nullable String getNamespaceQualifierName();

  @Nullable String getSpaceQualifierName();

}
