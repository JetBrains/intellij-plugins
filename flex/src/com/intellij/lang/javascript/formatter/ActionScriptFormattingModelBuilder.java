// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.formatter;

import com.intellij.formatting.FormattingMode;
import com.intellij.lang.ASTNode;
import com.intellij.lang.Language;
import com.intellij.lang.javascript.formatter.blocks.JSBlock;
import com.intellij.lang.javascript.formatter.blocks.SubBlockVisitor;
import com.intellij.lang.javascript.formatter.blocks.alignment.ASTNodeBasedAlignmentFactory;
import com.intellij.psi.codeStyle.CodeStyleSettings;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The formatter of ActionScript. It uses {@link ActionScriptSpacingProcessor} and {@link ActionScriptSubBlockVisitor}.
 */
public final class ActionScriptFormattingModelBuilder extends JavascriptFormattingModelBuilder {
  @Override
  protected @NotNull JSBlockContext createBlockFactory(CodeStyleSettings settings, Language dialect, FormattingMode mode) {
    return new ActionScriptBlockContext(settings, dialect, mode);
  }

  private static final class ActionScriptBlockContext extends JSBlockContext {
    ActionScriptBlockContext(@NotNull CodeStyleSettings topSettings, @NotNull Language dialect, @NotNull FormattingMode mode) {
      super(topSettings, dialect, null, mode);
    }

    @Override
    protected @NotNull JSSpacingProcessor createSpacingProcessor(ASTNode node, ASTNode child1, ASTNode child2) {
      return new ActionScriptSpacingProcessor(node, child1, child2, getTopSettings(), getDialect(), getDialectSettings());
    }

    @Override
    public @NotNull SubBlockVisitor createSubBlockVisitor(@NotNull JSBlock parentBlock,
                                                          @Nullable ASTNodeBasedAlignmentFactory alignmentFactory) {
      return new ActionScriptSubBlockVisitor(parentBlock, alignmentFactory, this);
    }
  }
}
