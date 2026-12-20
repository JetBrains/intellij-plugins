/*
 * Copyright (c) 2000-2005 by JetBrains s.r.o. All Rights Reserved.
 * Use is subject to license terms.
 */
package com.intellij.lang.javascript.psi.manipulators;

import com.intellij.lang.javascript.psi.ecmal4.impl.JSIncludeDirectiveImpl;
import com.intellij.lang.javascript.psi.impl.JSPsiElementFactory;

public class JSIncludeDirectiveManipulator extends JSAbstractElementManipulator<JSIncludeDirectiveImpl> {
  @Override
  protected JSIncludeDirectiveImpl createTree(final String newText,
                                              final JSIncludeDirectiveImpl context) {
    return JSPsiElementFactory.createJSSourceElement(newText, context, JSIncludeDirectiveImpl.class);
  }
}
