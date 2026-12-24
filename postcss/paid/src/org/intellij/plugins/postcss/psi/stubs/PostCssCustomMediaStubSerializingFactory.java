package org.intellij.plugins.postcss.psi.stubs;

import com.intellij.psi.css.impl.stubs.CssSimpleNamedStubSerializingFactory;
import com.intellij.psi.css.impl.stubs.base.CssNamedStub;
import com.intellij.psi.stubs.IndexSink;
import com.intellij.psi.stubs.StubElement;
import com.intellij.psi.stubs.StubInputStream;
import org.intellij.plugins.postcss.PostCssElementTypes;
import org.intellij.plugins.postcss.psi.PostCssCustomMedia;
import org.intellij.plugins.postcss.psi.impl.PostCssCustomMediaImpl;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

final class PostCssCustomMediaStubSerializingFactory extends CssSimpleNamedStubSerializingFactory<PostCssCustomMedia> {
  PostCssCustomMediaStubSerializingFactory() {
    super(PostCssElementTypes.POST_CSS_CUSTOM_MEDIA);
  }

  @Override
  public @NotNull PostCssCustomMedia createPsi(@NotNull CssNamedStub<PostCssCustomMedia> stub) {
    return new PostCssCustomMediaImpl(stub, getElementType());
  }

  // The Kotlin base class declares `StubElement<?>`, which javac does not accept as an implementation for the raw `StubElement`.
  @Override
  @SuppressWarnings("rawtypes")
  public @NotNull CssNamedStub<PostCssCustomMedia> deserialize(@NotNull StubInputStream dataStream, @Nullable StubElement parentStub) {
    return super.deserialize(dataStream, parentStub);
  }

  @Override
  public void indexStub(@NotNull CssNamedStub<PostCssCustomMedia> stub, @NotNull IndexSink sink) {
    sink.occurrence(PostCssStubIndexKeys.CUSTOM_MEDIA, stub.getName());
  }
}
