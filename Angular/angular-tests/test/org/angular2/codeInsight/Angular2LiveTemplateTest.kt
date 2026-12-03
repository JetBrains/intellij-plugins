// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight

import com.intellij.codeInsight.template.Template
import com.intellij.codeInsight.template.TemplateManager
import com.intellij.codeInsight.template.impl.InvokeTemplateAction
import com.intellij.codeInsight.template.impl.LiveTemplateCompletionContributor
import com.intellij.codeInsight.template.impl.TemplateImpl
import com.intellij.lang.ecmascript6.psi.impl.JSImportsCoroutineScope
import com.intellij.lang.javascript.JSCompletionFixture
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.utils.coroutines.waitCoroutinesBlocking
import org.angular2.Angular2Fixture
import org.angular2.TestServiceKinds
import org.angular2.TypeScriptServiceKind
import org.angular2.TypeScriptServiceKind.None
import org.angular2.TypeScriptServiceKind.TsGoProxy
import org.angular2.TypeScriptServiceKind.TsKotlin
import org.angular2.TypeScriptServiceKind.TsKotlinLs
import org.angular2.angular2Fixture
import org.angular2.codeInsight.Angular2LiveTemplateTest.TestMode.NO_COMPLETION
import org.angular2.codeInsight.Angular2LiveTemplateTest.TestMode.WITH_COMPLETION
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@TestApplication
@TestServiceKinds(None, TsKotlin, TsKotlinLs, TsGoProxy)
class Angular2LiveTemplateTest(serviceKind: TypeScriptServiceKind) {

  private val angular: Angular2Fixture by angular2Fixture("liveTemplate", serviceKind)

  @BeforeEach
  fun setUp() {
    LiveTemplateCompletionContributor.setShowTemplatesInTests(true, angular.testRootDisposable)
  }

  @Test
  fun testTemplateComponent() =
    doTest("import { Component } from '@angular/core';\n\n@Component({ template: `<div a-cla<caret>></div>` })\nexport class AppComponent {}",
           "a-class")

  @Test
  fun testTemplateHtml() =
    doTest("<div a-cla<caret>></div>", "a-class", extension = "html")

  @Test
  fun testTemplateNoCompletion() =
    doTest("a-cla<caret>", "a-class", testMode = NO_COMPLETION)

  @Test
  fun testExpression() =
    doTest("let routes = [a-rou<caret>];", "a-route-path-404")

  @Test
  fun testExpressionNoCompletion() =
    doTest("class AppComponent {\na-rou<caret>\n}", "a-route-path-404", testMode = NO_COMPLETION)

  @Test
  fun testTopLevelStatement() =
    doTest("a-guard<caret>", "a-guard-can-activate")

  @Test
  fun testTopLevelStatementNoCompletion() =
    doTest("class AppComponent {\na-guard<caret>\n}", "a-guard-can-activate", testMode = NO_COMPLETION)

  @Test
  fun testStatement() =
    doTest("class AppComponent {\nfetchData() {\na-http<caret>\n}\n}", "a-httpclient-get")

  @Test
  fun testStatementNoCompletion() =
    doTest("class AppComponent {\na-http<caret>\n}", "a-httpclient-get", testMode = NO_COMPLETION)

  @Test
  fun testClass() =
    doTest("class AppComponent {\na-route<caret>\n}", "a-router-events")

  @Test
  fun testClassNoCompletion() =
    doTest("a-route<caret>", "a-router-events", testMode = NO_COMPLETION)

  @Test
  fun testUnambiguousAutoImportEnabled() {
    val template = TemplateManager.getInstance(angular.project).createTemplate("", "", "injectable: Injectable;\$END\$")
    template.setValue(Template.Property.USE_STATIC_IMPORT_IF_POSSIBLE, true)
    angular.doConfiguredTest(checkResult = true, additionalFiles = listOf("injectable.ts")) {
      InvokeTemplateAction(template as TemplateImpl?, editor, project, HashSet()).perform()
      waitCoroutinesBlocking(JSImportsCoroutineScope.get(project))
    }
  }

  @Test
  fun testUnambiguousAutoImportDisabled() {
    val template = TemplateManager.getInstance(angular.project).createTemplate("", "", "injectable: Injectable;\$END\$")
    angular.doConfiguredTest(checkResult = true, additionalFiles = listOf("injectable.ts")) {
      InvokeTemplateAction(template as TemplateImpl?, editor, project, HashSet()).perform()
      waitCoroutinesBlocking(JSImportsCoroutineScope.get(project))
    }
  }

  private fun doTest(fileContents: String, variant: String, testMode: TestMode = WITH_COMPLETION, extension: String = angular.defaultExtension) =
    angular.doConfiguredTest(fileContents = fileContents, extension = extension) {
      when (testMode) {
        WITH_COMPLETION -> JSCompletionFixture.checkWeHaveInCompletion(completeBasic(), variant)
        else -> JSCompletionFixture.checkNoCompletion(completeBasic(), variant)
      }
    }

  private enum class TestMode {
    WITH_COMPLETION,
    NO_COMPLETION
  }
}
