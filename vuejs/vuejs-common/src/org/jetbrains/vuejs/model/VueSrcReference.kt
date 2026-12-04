// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.model

import com.intellij.lang.javascript.psi.util.stubSafeGetAttribute
import com.intellij.psi.xml.XmlTag
import com.intellij.xml.util.HtmlUtil.SRC_ATTRIBUTE_NAME

fun XmlTag.hasSrcReference(): Boolean =
  !stubSafeGetAttribute(SRC_ATTRIBUTE_NAME)?.value.isNullOrBlank()
