// This is a generated file. Not intended for manual editing.
package org.intellij.prisma.lang.psi.impl;

import java.util.List;
import org.jetbrains.annotations.*;
import com.intellij.lang.ASTNode;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiElementVisitor;
import com.intellij.psi.util.PsiTreeUtil;
import static org.intellij.prisma.lang.psi.PrismaElementTypes.*;
import org.intellij.prisma.lang.psi.stubs.PrismaGenericBlockDeclarationStub;
import org.intellij.prisma.lang.psi.*;
import com.intellij.psi.stubs.IStubElementType;

public class PrismaGenericBlockDeclarationImpl extends PrismaDeclarationMixin<PrismaGenericBlockDeclarationStub> implements PrismaGenericBlockDeclaration {

  public PrismaGenericBlockDeclarationImpl(@NotNull ASTNode node) {
    super(node);
  }

  public PrismaGenericBlockDeclarationImpl(@NotNull PrismaGenericBlockDeclarationStub stub, @NotNull IStubElementType<?, ?> type) {
    super(stub, type);
  }

  public void accept(@NotNull PrismaVisitor visitor) {
    visitor.visitGenericBlockDeclaration(this);
  }

  @Override
  public void accept(@NotNull PsiElementVisitor visitor) {
    if (visitor instanceof PrismaVisitor) accept((PrismaVisitor)visitor);
    else super.accept(visitor);
  }

  @Override
  @Nullable
  public PrismaKeyValueBlock getKeyValueBlock() {
    return PsiTreeUtil.getChildOfType(this, PrismaKeyValueBlock.class);
  }

  @Override
  @Nullable
  public PsiElement getIdentifier() {
    return findChildByType(IDENTIFIER);
  }

}
