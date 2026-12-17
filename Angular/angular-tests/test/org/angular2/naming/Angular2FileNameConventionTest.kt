// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.naming

import com.intellij.lang.javascript.names.JSNameSuggestionsUtil
import com.intellij.lang.javascript.psi.ecmal4.JSClass
import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.readAction
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.util.ui.UIUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

/**
 * Checks the file name that a rename of an Angular class gives, through [JSNameSuggestionsUtil.fileNameFromElementName].
 *
 * A file name that matches the class name keeps its convention.
 * For another file name, the `schematics` of `angular.json` and then the Angular version select the convention.
 */
@TestApplication
class Angular2FileNameConventionTest {
  private val projectFixture = codeInsightProjectFixture()
  private val myFixture by codeInsightFixture(projectFixture)

  @ParameterizedTest
  @CsvSource(
    "^19.2.0, Component, UserProfile, user-profile.component",
    "^19.2.0, Directive, Highlight, highlight.directive",
    "^19.2.0, Injectable, UserStoreService, user-store.service",
    "^19.2.0, NgModule, SharedModule, shared.module",
    "^19.2.0, Pipe, DateFormatPipe, date-format.pipe",
    "^20.0.0, Component, UserProfile, user-profile",
    "^20.0.0, Directive, Highlight, highlight",
    "^20.0.0, Injectable, UserStore, user-store",
    "^20.0.0, NgModule, SharedModule, shared-module",
    "^20.0.0, Pipe, DateFormatPipe, date-format-pipe",
    "^22.0.0, Component, FilterMenuPanel, filter-menu-panel",
    "^22.0.0, Pipe, DateFormat, date-format-pipe",
  )
  fun `the Angular version selects the convention of a file that does not match the class`(
    range: String, decorator: String, newClassName: String, expected: String,
  ): Unit = doTest(
    expected,
    newClassName,
    "package.json" to dependencies(range),
    CLASS_FILE to entityClass(decorator, "Misnamed"),
  )

  @Test
  fun `the old convention applies without angular core`(): Unit = doTest(
    "user-profile.component",
    "UserProfile",
    "package.json" to """{ "dependencies": { "foo": "1.0.0" } }""",
    CLASS_FILE to entityClass("Component", "Misnamed"),
  )

  @ParameterizedTest
  @CsvSource(
    "Component, UserProfileComponent, user-profile.component",
    "Directive, HighlightDirective, highlight.directive",
    "Injectable, UserStoreService, user-store.service",
    "NgModule, SharedModule, shared.module",
    "Pipe, DateFormatPipe, date-format.pipe",
  )
  fun `the previous style guide config of Angular 20 keeps the old convention`(
    decorator: String, newClassName: String, expected: String,
  ): Unit = doTest(
    expected,
    newClassName,
    "package.json" to dependencies("^20.0.0"),
    "angular.json" to angularJson(workspaceSchematics = PREVIOUS_STYLE_GUIDE),
    CLASS_FILE to entityClass(decorator, "Misnamed"),
  )

  @Test
  fun `the type of the project config wins over the type of the workspace config`(): Unit = doTest(
    "user-profile",
    "UserProfile",
    "package.json" to dependencies("^20.0.0"),
    "angular.json" to angularJson(
      workspaceSchematics = PREVIOUS_STYLE_GUIDE,
      projectSchematics = """{ "@schematics/angular:component": { "type": "" } }""",
    ),
    CLASS_FILE to entityClass("Component", "Misnamed"),
  )

  @Test
  fun `the separator of the workspace config applies when the project config sets only the type`(): Unit = doTest(
    "date-format.pipe",
    "DateFormatPipe",
    "package.json" to dependencies("^20.0.0"),
    "angular.json" to angularJson(
      workspaceSchematics = """{ "@schematics/angular:pipe": { "typeSeparator": "." } }""",
      projectSchematics = """{ "@schematics/angular:pipe": { "skipTests": true } }""",
    ),
    CLASS_FILE to entityClass("Pipe", "Misnamed"),
  )

  @Test
  fun `a custom type of the config gives the type suffix`(): Unit = doTest(
    "user-profile.widget",
    "UserProfileWidget",
    "package.json" to dependencies("^20.0.0"),
    "angular.json" to angularJson(workspaceSchematics = """{ "@schematics/angular:component": { "type": "widget" } }"""),
    CLASS_FILE to entityClass("Component", "Misnamed"),
  )

  @Test
  fun `a schematic default of a wrong type does not stop the read of the config`(): Unit = doTest(
    "date-format.pipe",
    "DateFormatPipe",
    "package.json" to dependencies("^20.0.0"),
    "angular.json" to angularJson(workspaceSchematics = """
      {
        "@schematics/angular:component": true,
        "@schematics/angular:directive": { "type": 1 },
        "@schematics/angular:pipe": { "typeSeparator": "." }
      }""".trimIndent()),
    CLASS_FILE to entityClass("Pipe", "Misnamed"),
  )

  @Test
  fun `a null schematics value does not stop the read of the config`(): Unit = doTest(
    "date-format.pipe",
    "DateFormatPipe",
    "package.json" to dependencies("^20.0.0"),
    "angular.json" to angularJson(
      workspaceSchematics = "null",
      projectSchematics = """{ "@schematics/angular:pipe": { "typeSeparator": "." } }""",
    ),
    CLASS_FILE to entityClass("Pipe", "Misnamed"),
  )

  @ParameterizedTest
  @CsvSource(
    // WEB-78875: a file without a type suffix gets no suffix, also for Angular before 20.
    "^19.2.0, filter-menu.ts, Component, FilterMenu, FilterMenuPanel, filter-menu-panel",
    "^22.0.0, filter-menu.ts, Component, FilterMenu, FilterMenuPanel, filter-menu-panel",
    "^22.0.0, app.ts, Component, App, Root, root",
    "^22.0.0, user-store.ts, Injectable, UserStore, UserCache, user-cache",
    // A file with a type suffix keeps the suffix, also for Angular 20 and later.
    "^22.0.0, user-profile.component.ts, Component, UserProfileComponent, UserCardComponent, user-card.component",
    "^22.0.0, user-profile.component.ts, Component, UserProfileComponent, UserCard, user-card.component",
    "^22.0.0, shared.module.ts, NgModule, SharedModule, Module, module",
    // The hyphen separator of Angular 20 stays.
    "^19.2.0, date-format-pipe.ts, Pipe, DateFormatPipe, TimeFormatPipe, time-format-pipe",
    "^22.0.0, shared-module.ts, NgModule, SharedModule, CommonUiModule, common-ui-module",
    // A type that is not the type of the decorator stays, like an Ionic page or a class-based guard.
    "^19.2.0, home.page.ts, Component, HomePage, ProfilePage, profile.page",
    "^19.2.0, auth.guard.ts, Injectable, AuthGuard, AdminGuard, admin.guard",
    "^19.2.0, user-profile.smart-component.ts, Component, UserProfileSmartComponent, UserCardSmartComponent, user-card.smart-component",
    // A custom type stays only when the new class name ends with it, so a version is not a type.
    "^19.2.0, home.page.ts, Component, HomePage, Profile, profile",
    "^19.2.0, api.v1.ts, Injectable, ApiV1, ApiV2, api-v2",
    // A camel case name before the type stays, like the file of an old pipe.
    "^19.2.0, dateFormat.pipe.ts, Pipe, DateFormatPipe, TimeFormatPipe, timeFormat.pipe",
    "^22.0.0, userProfile.component.ts, Component, UserProfileComponent, UserCardComponent, userCard.component",
  )
  fun `a file that matches the class keeps its convention`(
    range: String, fileName: String, decorator: String, className: String, newClassName: String, expected: String,
  ): Unit = doTest(
    expected,
    newClassName,
    "package.json" to dependencies(range),
    "angular.json" to angularJson(workspaceSchematics = PREVIOUS_STYLE_GUIDE),
    "src/app/$fileName" to entityClass(decorator, className),
    classFile = "src/app/$fileName",
  )

  @Test
  fun `a file in a case style that Angular does not use follows the JavaScript code style`(): Unit = doTest(
    "UserCard",
    "UserCard",
    "package.json" to dependencies("^22.0.0"),
    "src/app/UserProfile.ts" to entityClass("Component", "UserProfile"),
    classFile = "src/app/UserProfile.ts",
  )

  private fun doTest(
    expected: String,
    newClassName: String,
    vararg files: Pair<String, String>,
    classFile: String = CLASS_FILE,
  ): Unit = timeoutRunBlocking {
    for ((path, content) in files) {
      myFixture.addFileToProject(path, content)
    }
    withContext(Dispatchers.EDT) {
      UIUtil.dispatchAllInvocationEvents()
    }
    val virtualFile = myFixture.tempDirFixture.getFile(classFile)!!
    val actual = readAction {
      val psiFile = myFixture.psiManager.findFile(virtualFile)!!
      val jsClass = PsiTreeUtil.findChildOfType(psiFile, JSClass::class.java)!!
      JSNameSuggestionsUtil.fileNameFromElementName(jsClass, newClassName)
    }
    assertEquals(expected, actual)
  }

  private fun dependencies(range: String): String =
    """{ "dependencies": { "@angular/core": "$range" } }"""

  private fun entityClass(decorator: String, className: String): String =
    """
      import {$decorator} from '@angular/core';

      @$decorator({})
      export class $className {
      }
    """.trimIndent()

  private fun angularJson(workspaceSchematics: String? = null, projectSchematics: String? = null): String =
    """
      {
        "version": 1,
        ${workspaceSchematics?.let { "\"schematics\": $it," } ?: ""}
        "projects": {
          "app": {
            "projectType": "application",
            "root": "",
            "sourceRoot": "src"${projectSchematics?.let { ",\n\"schematics\": $it" } ?: ""}
          }
        }
      }
    """.trimIndent()

  private companion object {
    const val CLASS_FILE = "src/app/misc.ts"

    /** The `schematics` that the `previous-style-guide` migration of Angular 20 writes. */
    val PREVIOUS_STYLE_GUIDE = """
      {
        "@schematics/angular:component": { "type": "component" },
        "@schematics/angular:directive": { "type": "directive" },
        "@schematics/angular:service": { "type": "service" },
        "@schematics/angular:guard": { "typeSeparator": "." },
        "@schematics/angular:interceptor": { "typeSeparator": "." },
        "@schematics/angular:module": { "typeSeparator": "." },
        "@schematics/angular:pipe": { "typeSeparator": "." },
        "@schematics/angular:resolver": { "typeSeparator": "." }
      }
    """.trimIndent()
  }
}
