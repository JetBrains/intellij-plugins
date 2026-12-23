// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.actionscript.regexp

import com.intellij.javascript.backend.regexp.JSRegexpHost
import com.intellij.lang.javascript.flex.ActionScriptDialectDetector
import com.intellij.psi.PsiElement
import com.intellij.psi.impl.source.resolve.FileContextUtil
import org.intellij.lang.regexp.RegExpLanguageHost.Lookbehind
import org.intellij.lang.regexp.psi.RegExpElement
import org.intellij.lang.regexp.psi.RegExpGroup
import org.intellij.lang.regexp.psi.RegExpNamedGroupRef
import java.util.EnumSet

/**
 * Accepts the PCRE syntax in an ActionScript literal: the named groups `(?P<name>...)` and the lookbehind.
 * The platform selects the host by the class of the literal, so this host also serves JavaScript with the behavior of [JSRegexpHost].
 */
internal class ActionScriptRegexpHost : JSRegexpHost() {
  override fun supportsNamedGroupSyntax(group: RegExpGroup): Boolean =
    if (isInActionScript(group)) group.type == RegExpGroup.Type.PYTHON_NAMED_GROUP else super.supportsNamedGroupSyntax(group)

  override fun supportsNamedGroupRefSyntax(ref: RegExpNamedGroupRef): Boolean =
    if (isInActionScript(ref)) ref.isPythonNamedGroupRef else super.supportsNamedGroupRefSyntax(ref)

  override fun getSupportedNamedGroupTypes(context: RegExpElement): EnumSet<RegExpGroup.Type> =
    if (isInActionScript(context)) EnumSet.of(RegExpGroup.Type.PYTHON_NAMED_GROUP) else super.getSupportedNamedGroupTypes(context)

  override fun supportsLookbehind(lookbehindGroup: RegExpGroup): Lookbehind =
    if (isInActionScript(lookbehindGroup)) Lookbehind.VARIABLE_LENGTH_ALTERNATION else super.supportsLookbehind(lookbehindGroup)

  private fun isInActionScript(element: PsiElement): Boolean {
    val host = FileContextUtil.getFileContext(element.containingFile) ?: return false
    return ActionScriptDialectDetector.isActionScript(host)
  }
}
