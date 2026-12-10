// Copyright 2000-2020 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.angular2.lang

import com.intellij.openapi.fileTypes.FileType
import com.intellij.openapi.fileTypes.LanguageFileType
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.polySymbols.context.PolyContext
import com.intellij.polySymbols.framework.PolySymbolFramework.Companion.KIND_FRAMEWORK
import com.intellij.psi.PsiElement
import com.intellij.psi.stubs.StubBuildCachedValuesManager
import org.angular2.lang.html.Angular2HtmlDialect
import org.angular2.lang.html.Angular2TemplateSyntax

object Angular2LangUtil {
  const val ANGULAR_FRAMEWORK_ID: String = "angular"
  const val ANGULAR_FRAMEWORK_DISPLAY_NAME: String = "Angular"
  const val ANGULAR_CORE_PACKAGE: String = "@angular/core"
  const val ANGULAR_CORE_RX_INTEROP_PACKAGE: String = "@angular/core/rxjs-interop"
  const val ANGULAR_COMMON_PACKAGE: String = "@angular/common"
  const val ANGULAR_FORMS_PACKAGE: String = "@angular/forms"
  const val ANGULAR_ROUTER_PACKAGE: String = "@angular/router"
  const val ANGULAR_CLI_PACKAGE: String = "@angular/cli"
  const val `$IMPLICIT`: String = "\$implicit"
  const val EVENT_EMITTER: String = "EventEmitter"
  const val OUTPUT_CHANGE_SUFFIX: String = "Change"

  enum class AngularVersion {
    V_2, V_10, V_14_2, V_16, V_17, V_18, V_19, V_19_2,
    V_20, V_20_1, V_20_2, V_21, V_21_1, V_21_2, V_22, V_22_2,
  }

  @JvmStatic
  fun isAtLeastAngularVersion(context: PsiElement, version: AngularVersion): Boolean {
    PolyContext.get("angular-version", context)
      ?.let { AngularVersion.valueOf(it) }
      ?.let { return it.ordinal >= version.ordinal }
    return version == AngularVersion.V_2
  }

  @JvmStatic
  fun isAngular2Context(context: PsiElement): Boolean =
    if (StubBuildCachedValuesManager.isBuildingStubs)
      true
    else
      PolyContext.get(KIND_FRAMEWORK, context) == ANGULAR_FRAMEWORK_ID

  @JvmStatic
  fun getTemplateSyntax(context: PsiElement?): Angular2TemplateSyntax =
    getTemplateSyntax { context?.let { PolyContext.get("angular-template-syntax", it) } }

  @JvmStatic
  fun getTemplateSyntax(project: Project?, context: VirtualFile?): Angular2TemplateSyntax =
    getTemplateSyntax {
      if (project != null && context != null)
        PolyContext.get("angular-template-syntax", context, project)
      else
        null
    }

  @JvmStatic
  fun isAngular2Context(project: Project, context: VirtualFile): Boolean {
    return PolyContext.get(KIND_FRAMEWORK, context, project) == ANGULAR_FRAMEWORK_ID
  }

  fun isAngular2HtmlFileType(fileType: FileType?): Boolean =
    fileType is LanguageFileType && fileType.language.let { it is Angular2HtmlDialect && !it.svgDialect }

  fun isAngular2SvgFileType(fileType: FileType?): Boolean =
    fileType is LanguageFileType && fileType.language.let { it is Angular2HtmlDialect && it.svgDialect }

  private fun getTemplateSyntax(contextProvider: () -> String?): Angular2TemplateSyntax =
    contextProvider()
      ?.let { syntax -> Angular2TemplateSyntax.entries.find { it.name.equals(syntax, true) } }
    ?: Angular2TemplateSyntax.V_2

}