/*
 * Copyright (c) 2000-2005 by JetBrains s.r.o. All Rights Reserved.
 * Use is subject to license terms.
 */
package com.intellij.lang.javascript.psi.manipulators;

import com.intellij.lang.actionscript.psi.ActionScriptPsiImplUtil;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeNameValuePair;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.impl.JSPsiElementFactory;
import org.jetbrains.annotations.NonNls;

public class JSAttributeNameValuePairManipulator extends JSAbstractElementManipulator<JSAttributeNameValuePair> {
  @Override
  protected JSAttributeNameValuePair createTree(final String newText, final JSAttributeNameValuePair context) {
    @NonNls String ToCreate = "[A(" + newText + ")] class C {}";
    final JSClass element = JSPsiElementFactory.createJSClass(ToCreate, context);
    return ActionScriptPsiImplUtil.getAttributes(element.getAttributeList())[0].getValues()[0];
  }
}
