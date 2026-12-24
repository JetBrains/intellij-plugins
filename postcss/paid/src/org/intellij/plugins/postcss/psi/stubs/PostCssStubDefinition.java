package org.intellij.plugins.postcss.psi.stubs;

import com.intellij.psi.css.impl.stubs.CssStubDefinition;

final class PostCssStubDefinition extends CssStubDefinition {
  private static final int VERSION_OFFSET = 4;

  @Override
  public int getStubVersion() {
    return super.getStubVersion() + VERSION_OFFSET;
  }
}
