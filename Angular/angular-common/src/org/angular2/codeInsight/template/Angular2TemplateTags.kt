// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.template

import com.intellij.psi.xml.XmlTag
import org.angular2.web.ELEMENT_NG_TEMPLATE
import org.jetbrains.annotations.ApiStatus
import org.jetbrains.annotations.NonNls

@NonNls
private const val LEGACY_TEMPLATE_TAG = "template"

@ApiStatus.Internal
fun isTemplateTag(tag: XmlTag?): Boolean {
  return tag != null && isTemplateTag(tag.localName)
}

@ApiStatus.Internal
fun isTemplateTag(tagName: String?): Boolean {
  return ELEMENT_NG_TEMPLATE.equals(tagName!!, ignoreCase = true) || LEGACY_TEMPLATE_TAG.equals(tagName, ignoreCase = true)
}
