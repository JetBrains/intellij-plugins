package org.intellij.plugins.postcss.parser;

import com.intellij.lang.ASTNode;
import com.intellij.lang.PsiParser;
import com.intellij.lang.css.CSSParserDefinition;
import com.intellij.lexer.Lexer;
import com.intellij.openapi.project.Project;
import com.intellij.psi.FileViewProvider;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.css.impl.CssStubStylesheet;
import com.intellij.psi.tree.IElementType;
import com.intellij.psi.tree.IFileElementType;
import com.intellij.psi.tree.TokenSet;
import org.intellij.plugins.postcss.PostCssElementTypes;
import org.intellij.plugins.postcss.lexer.PostCssLexer;
import org.intellij.plugins.postcss.lexer.PostCssTokenTypes;
import org.intellij.plugins.postcss.psi.impl.PostCssCustomMediaImpl;
import org.intellij.plugins.postcss.psi.impl.PostCssCustomSelectorImpl;
import org.intellij.plugins.postcss.psi.impl.PostCssFileImpl;
import org.jetbrains.annotations.NotNull;

public class PostCssParserDefinition extends CSSParserDefinition {

  @Override
  public @NotNull Lexer createLexer(Project project) {
    return new PostCssLexer();
  }

  @Override
  public @NotNull PsiElement createElement(ASTNode node) {
    IElementType type = node.getElementType();
    if (type == PostCssElementTypes.POST_CSS_STYLESHEET) {
      return new CssStubStylesheet(node);
    }
    else if (type == PostCssElementTypes.POST_CSS_CUSTOM_SELECTOR) {
      return new PostCssCustomSelectorImpl(node);
    }
    else if (type == PostCssElementTypes.POST_CSS_CUSTOM_MEDIA) {
      return new PostCssCustomMediaImpl(node);
    }
    return super.createElement(node);
  }

  @Override
  public @NotNull PsiFile createFile(@NotNull FileViewProvider viewProvider) {
    return new PostCssFileImpl(viewProvider);
  }

  @Override
  public @NotNull IFileElementType getFileNodeType() {
    return PostCssElementTypes.POST_CSS_FILE;
  }

  @Override
  public @NotNull TokenSet getCommentTokens() {
    return PostCssTokenTypes.POST_CSS_COMMENTS;
  }

  @Override
  public @NotNull PsiParser createParser(final Project project) {
    return new PostCssParser();
  }
}
