package org.intellij.plugins.postcss;

import com.intellij.psi.css.impl.CssElementTypeImpl;
import com.intellij.psi.css.impl.util.CssStylesheetElementTypeBase;

final class PostCssStylesheetElementType extends CssElementTypeImpl.ExStub implements CssStylesheetElementTypeBase {
  PostCssStylesheetElementType() {
    super("POST_CSS_STYLESHEET", PostCssLanguage.INSTANCE);
  }
}
