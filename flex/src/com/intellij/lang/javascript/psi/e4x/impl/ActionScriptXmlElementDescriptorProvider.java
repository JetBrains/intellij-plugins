// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.psi.e4x.impl;

import com.intellij.lang.javascript.flex.FlexSupportLoader;
import com.intellij.lang.javascript.psi.JSXmlLiteralExpression;
import com.intellij.psi.impl.source.xml.XmlElementDescriptorProvider;
import com.intellij.psi.xml.XmlTag;
import com.intellij.xml.XmlElementDescriptor;
import org.jetbrains.annotations.Nullable;

final class ActionScriptXmlElementDescriptorProvider implements XmlElementDescriptorProvider {
  @Override
  public @Nullable XmlElementDescriptor getDescriptor(XmlTag tag) {
    if (tag instanceof JSXmlLiteralExpression && tag.getLanguage() == FlexSupportLoader.ECMA_SCRIPT_L4) {
      return ActionScriptXmlElementDescriptor.INSTANCE;
    }
    return null;
  }
}
