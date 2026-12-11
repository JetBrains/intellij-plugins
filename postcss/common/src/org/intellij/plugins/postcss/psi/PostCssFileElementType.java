package org.intellij.plugins.postcss.psi;

import com.intellij.lang.css.CSSLanguage;
import com.intellij.psi.stubs.LanguageStubDefinition;
import com.intellij.psi.stubs.StubElementRegistryServiceImplKt;
import com.intellij.psi.tree.IStubFileElementType;
import org.intellij.plugins.postcss.PostCssLanguage;
import org.jetbrains.annotations.NotNull;

public class PostCssFileElementType extends IStubFileElementType {
  private static final int MY_STUB_VERSION = 3;

  public PostCssFileElementType() {
    super("POST_CSS_FILE", PostCssLanguage.INSTANCE);
  }

  /**
   * Adds the stub version of CSS, which the backend registers. The frontend builds no stubs and has no CSS stub definition.
   */
  @Override
  public int getStubVersion() {
    LanguageStubDefinition cssStubDefinition = StubElementRegistryServiceImplKt.STUB_DEFINITION_EP.forLanguage(CSSLanguage.INSTANCE);
    return super.getStubVersion() + (cssStubDefinition != null ? cssStubDefinition.getStubVersion() : 0) + MY_STUB_VERSION;
  }

  @Override
  public @NotNull String getExternalId() {
    return "postcss.file";
  }
}
