// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.lang

import com.intellij.polySymbols.context.StaticPolyContextRulesProvider
import org.angular2.lang.html.Angular2TemplateSyntax

/**
 * Declares the names of the Angular context kinds that only a `.jb-context` file selects. The names have no condition.
 */
internal class Angular2ContextFileRulesProvider : StaticPolyContextRulesProvider({
  contextKind(Angular2LangUtil.VERSION_CONTEXT_KIND) {
    Angular2LangUtil.AngularVersion.entries.forEach { contextName(it.name) {} }
  }
  contextKind(Angular2LangUtil.TEMPLATE_SYNTAX_CONTEXT_KIND) {
    Angular2TemplateSyntax.entries.forEach { contextName(it.name) {} }
  }
  contextKind(Angular2LangUtil.SERVICE_SUPPORT_CONTEXT_KIND) {
    contextName("true") {}
    contextName("false") {}
  }
})
