// This is a generated file. Not intended for manual editing.
package org.intellij.prisma.lang.psi;

import java.util.List;
import org.jetbrains.annotations.*;
import com.intellij.psi.PsiElement;

public interface PrismaNamespaceBlock extends PrismaBlock {

  @NotNull
  List<PrismaCapabilitiesDeclaration> getCapabilitiesDeclarationList();

  @NotNull
  List<PrismaDatasourceDeclaration> getDatasourceDeclarationList();

  @NotNull
  List<PrismaEnumDeclaration> getEnumDeclarationList();

  @NotNull
  List<PrismaGeneratorDeclaration> getGeneratorDeclarationList();

  @NotNull
  List<PrismaGenericBlockDeclaration> getGenericBlockDeclarationList();

  @NotNull
  List<PrismaMixinDeclaration> getMixinDeclarationList();

  @NotNull
  List<PrismaModelDeclaration> getModelDeclarationList();

  @NotNull
  List<PrismaNamespaceDeclaration> getNamespaceDeclarationList();

  @NotNull
  List<PrismaTypeDeclaration> getTypeDeclarationList();

  @NotNull
  List<PrismaTypesDeclaration> getTypesDeclarationList();

  @NotNull
  List<PrismaViewDeclaration> getViewDeclarationList();

}
