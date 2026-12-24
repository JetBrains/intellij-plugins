package org.intellij.plugins.postcss.psi.stubs;

import com.intellij.psi.css.impl.stubs.CssFileStubSerializer;
import com.intellij.psi.css.impl.stubs.CssStylesheetStubSerializingFactory;
import com.intellij.psi.stubs.StubRegistry;
import com.intellij.psi.stubs.StubRegistryExtension;
import org.intellij.plugins.postcss.PostCssElementTypes;
import org.intellij.plugins.postcss.PostCssLanguage;
import org.jetbrains.annotations.NotNull;

/**
 * Registers the PostCSS stubs together with the stub indexes.
 * The basic plugin alone registers no serializer, so the platform builds no stubs for PostCSS there.
 */
final class PostCssStubRegistryExtension implements StubRegistryExtension {
  @Override
  public void register(@NotNull StubRegistry registry) {
    registry.registerStubSerializer(PostCssElementTypes.POST_CSS_FILE, new CssFileStubSerializer(PostCssLanguage.INSTANCE));
    registry.registerStubSerializingFactory(PostCssElementTypes.POST_CSS_STYLESHEET,
                                            new CssStylesheetStubSerializingFactory(PostCssElementTypes.POST_CSS_STYLESHEET));
    registry.registerStubSerializingFactory(PostCssElementTypes.POST_CSS_CUSTOM_SELECTOR, new PostCssCustomSelectorStubSerializingFactory());
    registry.registerStubSerializingFactory(PostCssElementTypes.POST_CSS_CUSTOM_MEDIA, new PostCssCustomMediaStubSerializingFactory());
  }
}
