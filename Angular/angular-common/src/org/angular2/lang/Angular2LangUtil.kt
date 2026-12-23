// Copyright 2000-2020 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.angular2.lang

import com.intellij.javascript.web.common.NODE_PACKAGES
import com.intellij.javascript.web.common.NodePackageVersion
import com.intellij.openapi.fileTypes.FileType
import com.intellij.openapi.fileTypes.LanguageFileType
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.polySymbols.context.PolyContext
import com.intellij.polySymbols.context.PolyContextPackage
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
  const val IONIC_ANGULAR_PACKAGE: String = "@ionic/angular"
  const val `$IMPLICIT`: String = "\$implicit"
  const val EVENT_EMITTER: String = "EventEmitter"
  const val OUTPUT_CHANGE_SUFFIX: String = "Change"

  /**
   * The `@angular/core` package. Its version selects the template syntax, so a change of the version rescans the project.
   */
  @JvmField
  val ANGULAR_CORE: PolyContextPackage<NodePackageVersion> = NODE_PACKAGES.pkg(ANGULAR_CORE_PACKAGE)

  /**
   * The `@ionic/angular` package. It adds the Ionic lifecycle hooks to the static Angular symbols.
   */
  @JvmField
  val IONIC_ANGULAR: PolyContextPackage<NodePackageVersion> = NODE_PACKAGES.pkg(IONIC_ANGULAR_PACKAGE)

  enum class AngularVersion(val major: Int, val minor: Int = 0) {
    V_2(2), V_10(10), V_14_2(14, 2), V_16(16), V_17(17), V_17_2(17, 2), V_18(18), V_19(19), V_19_2(19, 2),
    V_20(20), V_20_1(20, 1), V_20_2(20, 2), V_21(21), V_21_1(21, 1), V_21_2(21, 2), V_22(22), V_22_2(22, 2),
  }

  /**
   * Gives true if the Angular version of [context] is equal to or higher than [version].
   * The `angular-version` context wins, so a `.jb-context` file can set the version.
   * Otherwise, the `@angular/core` version is used.
   * Without `@angular/core`, only [AngularVersion.V_2] gives true.
   * A version without a SemVer value counts as [UNKNOWN_VERSION_MAJOR].[UNKNOWN_VERSION_MINOR].
   */
  @JvmStatic
  fun isAtLeastAngularVersion(context: PsiElement, version: AngularVersion): Boolean =
    isAtLeastAngularVersion(version, PolyContext.get(VERSION_CONTEXT_KIND, context)) {
      PolyContext.getPackageVersion(ANGULAR_CORE, context)
    }

  /**
   * Gives true if the `@angular/core` version of [context] is equal to or higher than [version],
   * like [isAtLeastAngularVersion] for a [PsiElement].
   */
  @JvmStatic
  fun isAtLeastAngularVersion(project: Project, context: VirtualFile, version: AngularVersion): Boolean =
    isAtLeastAngularVersion(version, PolyContext.get(VERSION_CONTEXT_KIND, context, project)) {
      PolyContext.getPackageVersion(ANGULAR_CORE, context, project)
    }

  @JvmStatic
  fun isAngular2Context(context: PsiElement): Boolean =
    if (StubBuildCachedValuesManager.isBuildingStubs)
      true
    else
      PolyContext.get(KIND_FRAMEWORK, context) == ANGULAR_FRAMEWORK_ID

  /**
   * Gives the template syntax of [context].
   * The `angular-template-syntax` context wins, so a `.jb-context` file can set the syntax.
   * Otherwise, the `@angular/core` version selects the syntax.
   */
  @JvmStatic
  fun getTemplateSyntax(context: PsiElement?): Angular2TemplateSyntax =
    if (context == null)
      Angular2TemplateSyntax.V_2
    else
      getTemplateSyntax(PolyContext.get(TEMPLATE_SYNTAX_CONTEXT_KIND, context)) {
        PolyContext.getPackageVersion(ANGULAR_CORE, context)
      }

  /**
   * Gives the template syntax of [context], like [getTemplateSyntax] for a [PsiElement].
   */
  @JvmStatic
  fun getTemplateSyntax(project: Project?, context: VirtualFile?): Angular2TemplateSyntax =
    if (project == null || context == null)
      Angular2TemplateSyntax.V_2
    else
      getTemplateSyntax(PolyContext.get(TEMPLATE_SYNTAX_CONTEXT_KIND, context, project)) {
        PolyContext.getPackageVersion(ANGULAR_CORE, context, project)
      }

  @JvmStatic
  fun isAngular2Context(project: Project, context: VirtualFile): Boolean {
    return PolyContext.get(KIND_FRAMEWORK, context, project) == ANGULAR_FRAMEWORK_ID
  }

  fun isAngular2HtmlFileType(fileType: FileType?): Boolean =
    fileType is LanguageFileType && fileType.language.let { it is Angular2HtmlDialect && !it.svgDialect }

  fun isAngular2SvgFileType(fileType: FileType?): Boolean =
    fileType is LanguageFileType && fileType.language.let { it is Angular2HtmlDialect && it.svgDialect }

  /**
   * The context kind that turns the Angular service off with the value `false`. Another value turns the service on.
   */
  const val SERVICE_SUPPORT_CONTEXT_KIND: String = "angular-service-support"

  internal const val TEMPLATE_SYNTAX_CONTEXT_KIND: String = "angular-template-syntax"
  internal const val VERSION_CONTEXT_KIND: String = "angular-version"

  private fun isAtLeastAngularVersion(
    version: AngularVersion,
    versionFromContext: String?,
    versionProvider: () -> NodePackageVersion?,
  ): Boolean {
    versionFromContext
      ?.let { name -> AngularVersion.entries.find { it.name.equals(name, true) } }
      ?.let { return it >= version }
    return version == AngularVersion.V_2
           || isAtLeast(versionProvider(), version.major, version.minor)
  }

  /**
   * Gives true if [version] is equal to or higher than [major].[minor].
   * A `null` version gives false.
   * A version without a SemVer value, such as `*` or `latest`, counts as [UNKNOWN_VERSION_MAJOR].[UNKNOWN_VERSION_MINOR].
   */
  private fun isAtLeast(version: NodePackageVersion?, major: Int, minor: Int = 0): Boolean =
    when {
      version == null -> false
      version.semVer == null -> UNKNOWN_VERSION_MAJOR > major || (UNKNOWN_VERSION_MAJOR == major && UNKNOWN_VERSION_MINOR >= minor)
      else -> version.isAtLeast(major, minor)
    }

  /**
   * The Angular version of an `@angular/core` version without a SemVer value.
   * The Web Types registry used the `angular@18.1.0` file for such a version, so the features of 18.1 stay.
   */
  private const val UNKNOWN_VERSION_MAJOR: Int = 18
  private const val UNKNOWN_VERSION_MINOR: Int = 1

  private fun getTemplateSyntax(syntaxFromContext: String?, versionProvider: () -> NodePackageVersion?): Angular2TemplateSyntax {
    syntaxFromContext
      ?.let { syntax -> Angular2TemplateSyntax.entries.find { it.name.equals(syntax, true) } }
      ?.let { return it }
    val version = versionProvider()
    return when {
      isAtLeast(version, 22) -> Angular2TemplateSyntax.V_22
      isAtLeast(version, 20) -> Angular2TemplateSyntax.V_20
      isAtLeast(version, 18, 1) -> Angular2TemplateSyntax.V_18_1
      isAtLeast(version, 17) -> Angular2TemplateSyntax.V_17
      else -> Angular2TemplateSyntax.V_2
    }
  }

}