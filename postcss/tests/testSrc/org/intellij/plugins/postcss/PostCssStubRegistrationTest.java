package org.intellij.plugins.postcss;

import com.intellij.psi.stubs.ObjectStubSerializer;
import com.intellij.psi.stubs.StubElementRegistryService;
import com.intellij.psi.tree.IElementType;
import com.intellij.testFramework.junit5.TestApplication;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The basic plugin can run without the full plugin, which registers the stub serializers.
 * An element type that is itself a serializer then makes the indexing fail with "No ID found for serializer".
 */
@TestApplication
public class PostCssStubRegistrationTest {
  private static final List<IElementType> STUBBED_TYPES = List.of(
    PostCssElementTypes.POST_CSS_FILE,
    PostCssElementTypes.POST_CSS_STYLESHEET,
    PostCssElementTypes.POST_CSS_CUSTOM_SELECTOR,
    PostCssElementTypes.POST_CSS_CUSTOM_MEDIA
  );

  @Test
  public void elementTypesOfTheBasicPluginAreNotSerializers() {
    assertThat(STUBBED_TYPES).noneMatch(type -> type instanceof ObjectStubSerializer<?, ?>);
  }

  @Test
  public void fullPluginRegistersTheSerializers() {
    StubElementRegistryService registry = StubElementRegistryService.getInstance();
    assertThat(STUBBED_TYPES).allSatisfy(type -> assertThat(registry.getStubSerializer(type)).isNotNull());
    assertThat(registry.getStubDescriptor(PostCssLanguage.INSTANCE)).isNotNull();
  }
}
