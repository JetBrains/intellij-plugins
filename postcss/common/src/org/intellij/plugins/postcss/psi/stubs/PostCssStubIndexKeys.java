// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.plugins.postcss.psi.stubs;

import com.intellij.psi.stubs.StubIndexKey;
import org.intellij.plugins.postcss.psi.PostCssCustomMedia;
import org.intellij.plugins.postcss.psi.PostCssCustomSelector;
import org.jetbrains.annotations.ApiStatus;

/**
 * The keys of the PostCSS stub indexes. The stub element types write the keys, and the backend registers the indexes.
 */
@ApiStatus.Internal
public final class PostCssStubIndexKeys {
  public static final StubIndexKey<String, PostCssCustomMedia> CUSTOM_MEDIA = StubIndexKey.createIndexKey("postcss.custom.media");
  public static final StubIndexKey<String, PostCssCustomSelector> CUSTOM_SELECTOR = StubIndexKey.createIndexKey("postcss.custom.selector");

  private PostCssStubIndexKeys() {
  }
}
