package org.intellij.plugins.postcss.psi.stubs;

import com.intellij.psi.css.impl.stubs.CssSimpleNamedStubSerializingFactory;
import com.intellij.psi.css.impl.stubs.base.CssNamedStub;
import com.intellij.psi.stubs.IndexSink;
import com.intellij.psi.stubs.StubElement;
import com.intellij.psi.stubs.StubInputStream;
import org.intellij.plugins.postcss.PostCssElementTypes;
import org.intellij.plugins.postcss.psi.PostCssCustomSelector;
import org.intellij.plugins.postcss.psi.impl.PostCssCustomSelectorImpl;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

final class PostCssCustomSelectorStubSerializingFactory extends CssSimpleNamedStubSerializingFactory<PostCssCustomSelector> {
  PostCssCustomSelectorStubSerializingFactory() {
    super(PostCssElementTypes.POST_CSS_CUSTOM_SELECTOR);
  }

  @Override
  public @NotNull PostCssCustomSelector createPsi(@NotNull CssNamedStub<PostCssCustomSelector> stub) {
    return new PostCssCustomSelectorImpl(stub, getElementType());
  }

  // The Kotlin base class declares `StubElement<?>`, which javac does not accept as an implementation for the raw `StubElement`.
  @Override
  @SuppressWarnings("rawtypes")
  public @NotNull CssNamedStub<PostCssCustomSelector> deserialize(@NotNull StubInputStream dataStream, @Nullable StubElement parentStub) {
    return super.deserialize(dataStream, parentStub);
  }

  @Override
  public void indexStub(@NotNull CssNamedStub<PostCssCustomSelector> stub, @NotNull IndexSink sink) {
    sink.occurrence(PostCssStubIndexKeys.CUSTOM_SELECTOR, stub.getName());
  }
}
