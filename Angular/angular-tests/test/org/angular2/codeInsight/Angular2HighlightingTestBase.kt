// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight

import com.intellij.codeInsight.daemon.impl.analysis.HtmlUnknownTargetInspection
import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.javascript.testFramework.web.WebFrameworkTestModule
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.fileEditor.impl.LoadTextUtil
import com.intellij.polySymbols.testFramework.HybridFixtureContext
import com.intellij.polySymbols.testFramework.PolySymbolsTestConfigurator
import com.intellij.testFramework.ExpectedHighlightingData
import com.intellij.testFramework.fixtures.impl.CodeInsightTestFixtureImpl
import org.angular2.Angular2Fixture
import org.angular2.Angular2TemplateInspectionsProvider
import org.angular2.Angular2TestModule
import org.angular2.Angular2TestModule.ANGULAR_CORE_16_2_8
import org.angular2.Angular2TestModule.TS_LIB
import org.angular2.Angular2TsConfigFile
import org.angular2.TypeScriptServiceKind
import org.angular2.angular2Fixture
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import java.io.IOException

/**
 * The base of the Angular highlighting tests of the `highlighting` test data directory.
 * See [Angular2HighlightingTest] and [Angular2HighlightingEssentialsTest].
 */
abstract class Angular2HighlightingTestBase(serviceKind: TypeScriptServiceKind) {

  protected val angular: Angular2Fixture by angular2Fixture(serviceKind) { Angular2HighlightingFixture(it, serviceKind) }

  @BeforeEach
  fun setUp() {
    angular.fixture.enableInspections(Angular2TemplateInspectionsProvider())
  }

  protected fun checkAssetsHighlighting(
    vararg modules: Angular2TestModule,
    dirName: String = angular.defaultDirName,
    configureFileName: String,
  ) = checkHighlighting(
    *modules,
    dir = true,
    dirName = dirName,
    configureFileName = configureFileName,
    inspections = listOf(HtmlUnknownTargetInspection::class.java),
  )

  protected fun checkHighlighting(
    vararg modules: Angular2TestModule,
    dir: Boolean = false,
    dirName: String = angular.defaultDirName,
    checkInjections: Boolean = false,
    strictTemplates: Boolean = false,
    extension: String = "html",
    configureFileName: String = angular.getDefaultConfigureFileName(extension),
    checkSymbolNames: Boolean = false,
    checkInformation: Boolean = checkSymbolNames,
    checkWarnings: Boolean = true,
    checkWeakWarnings: Boolean = true,
    configurators: List<PolySymbolsTestConfigurator> = listOf(Angular2TsConfigFile(strictTemplates = strictTemplates)),
    inspections: Collection<Class<out LocalInspectionTool>> = emptyList(),
  ) {
    angular.doHighlightingTest(
      *modules,
      dir = dir,
      dirName = dirName,
      extension = extension,
      configureFileName = configureFileName,
      configurators = configurators,
      inspections = inspections,
      checkInjections = checkInjections,
      checkSymbolNames = checkSymbolNames,
      checkInformation = checkInformation,
      checkWarnings = checkWarnings,
      checkWeakWarnings = checkWeakWarnings,
    )
  }

  protected fun checkHighlightingWithCrLfEnsured() {
    val virtualFile = angular.fixture.file.virtualFile
    val data = ExpectedHighlightingData(angular.fixture.getEditor().getDocument(), true, true, false, true)
    data.init()
    WriteCommandAction.writeCommandAction(angular.project).withName("Change line separators").run<RuntimeException> {
      try {
        FileDocumentManager.getInstance().saveAllDocuments()
        LoadTextUtil.changeLineSeparators(angular.project, virtualFile, "\r\n", virtualFile)
        FileDocumentManager.getInstance().reloadFromDisk(angular.fixture.editor.document)
      }
      catch (e: IOException) {
        throw RuntimeException(e)
      }
    }
    assertEquals("\r\n", FileDocumentManager.getInstance().getLineSeparator(virtualFile, angular.project))
    (angular.fixture as CodeInsightTestFixtureImpl).collectAndCheckHighlighting(data)
    assertEquals("\r\n", FileDocumentManager.getInstance().getLineSeparator(virtualFile, angular.project))
  }

}

/**
 * Adds [TS_LIB] and a default `@angular/core` module to the modules of each configured test.
 */
private class Angular2HighlightingFixture(
  context: HybridFixtureContext,
  serviceKind: TypeScriptServiceKind,
) : Angular2Fixture(context, "highlighting", serviceKind) {

  override fun adjustModules(modules: Array<out WebFrameworkTestModule>): Array<out WebFrameworkTestModule> {
    val result = mutableSetOf(*modules)

    if (TS_LIB !in result) {
      result.add(TS_LIB)
    }

    if (result.flatMap { it.packageNames }.none { it == "@angular/core" }) {
      result.add(ANGULAR_CORE_16_2_8)
    }

    return result.toTypedArray()
  }
}
