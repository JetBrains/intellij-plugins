// This is a generated file. Not intended for manual editing.
package org.intellij.prisma.lang.psi.impl;

import java.util.List;
import org.jetbrains.annotations.*;
import com.intellij.lang.ASTNode;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiElementVisitor;
import com.intellij.psi.util.PsiTreeUtil;
import static org.intellij.prisma.lang.psi.PrismaElementTypes.*;
import org.intellij.prisma.lang.psi.*;

public class PrismaNamespaceBlockImpl extends PrismaBlockMixin implements PrismaNamespaceBlock {

  public PrismaNamespaceBlockImpl(@NotNull ASTNode node) {
    super(node);
  }

  public void accept(@NotNull PrismaVisitor visitor) {
    visitor.visitNamespaceBlock(this);
  }

  @Override
  public void accept(@NotNull PsiElementVisitor visitor) {
    if (visitor instanceof PrismaVisitor) accept((PrismaVisitor)visitor);
    else super.accept(visitor);
  }

  @Override
  @NotNull
  public List<PrismaCapabilitiesDeclaration> getCapabilitiesDeclarationList() {
    return PsiTreeUtil.getChildrenOfTypeAsList(this, PrismaCapabilitiesDeclaration.class);
  }

  @Override
  @NotNull
  public List<PrismaDatasourceDeclaration> getDatasourceDeclarationList() {
    return PsiTreeUtil.getChildrenOfTypeAsList(this, PrismaDatasourceDeclaration.class);
  }

  @Override
  @NotNull
  public List<PrismaEnumDeclaration> getEnumDeclarationList() {
    return PsiTreeUtil.getChildrenOfTypeAsList(this, PrismaEnumDeclaration.class);
  }

  @Override
  @NotNull
  public List<PrismaGeneratorDeclaration> getGeneratorDeclarationList() {
    return PsiTreeUtil.getChildrenOfTypeAsList(this, PrismaGeneratorDeclaration.class);
  }

  @Override
  @NotNull
  public List<PrismaGenericBlockDeclaration> getGenericBlockDeclarationList() {
    return PsiTreeUtil.getChildrenOfTypeAsList(this, PrismaGenericBlockDeclaration.class);
  }

  @Override
  @NotNull
  public List<PrismaMixinDeclaration> getMixinDeclarationList() {
    return PsiTreeUtil.getChildrenOfTypeAsList(this, PrismaMixinDeclaration.class);
  }

  @Override
  @NotNull
  public List<PrismaModelDeclaration> getModelDeclarationList() {
    return PsiTreeUtil.getChildrenOfTypeAsList(this, PrismaModelDeclaration.class);
  }

  @Override
  @NotNull
  public List<PrismaNamespaceDeclaration> getNamespaceDeclarationList() {
    return PsiTreeUtil.getChildrenOfTypeAsList(this, PrismaNamespaceDeclaration.class);
  }

  @Override
  @NotNull
  public List<PrismaTypeDeclaration> getTypeDeclarationList() {
    return PsiTreeUtil.getChildrenOfTypeAsList(this, PrismaTypeDeclaration.class);
  }

  @Override
  @NotNull
  public List<PrismaTypesDeclaration> getTypesDeclarationList() {
    return PsiTreeUtil.getChildrenOfTypeAsList(this, PrismaTypesDeclaration.class);
  }

  @Override
  @NotNull
  public List<PrismaViewDeclaration> getViewDeclarationList() {
    return PsiTreeUtil.getChildrenOfTypeAsList(this, PrismaViewDeclaration.class);
  }

}
