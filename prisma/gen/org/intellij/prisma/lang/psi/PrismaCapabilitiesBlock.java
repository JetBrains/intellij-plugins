// This is a generated file. Not intended for manual editing.
package org.intellij.prisma.lang.psi;

import java.util.List;
import org.jetbrains.annotations.*;
import com.intellij.psi.PsiElement;

public interface PrismaCapabilitiesBlock extends PrismaBlock {

  @NotNull
  List<PrismaCapabilityKey> getCapabilityKeyList();

  @NotNull
  List<PrismaMixinInclusion> getMixinInclusionList();

}
