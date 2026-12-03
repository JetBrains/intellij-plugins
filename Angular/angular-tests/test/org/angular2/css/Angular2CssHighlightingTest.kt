// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.css

import com.intellij.psi.css.inspections.CssUnusedSymbolInspection
import com.intellij.psi.css.inspections.invalid.CssUnknownTargetInspection
import com.intellij.testFramework.junit5.TestApplication
import org.angular2.Angular2Fixture
import org.angular2.Angular2TestModule
import org.angular2.TestServiceKinds
import org.angular2.TypeScriptServiceKind
import org.angular2.TypeScriptServiceKind.None
import org.angular2.TypeScriptServiceKind.TsGoProxy
import org.angular2.TypeScriptServiceKind.TsKotlin
import org.angular2.TypeScriptServiceKind.TsKotlinLs
import org.angular2.angular2Fixture
import org.jetbrains.plugins.scss.inspections.SassScssUnresolvedMixinInspection
import org.jetbrains.plugins.scss.inspections.SassScssUnresolvedVariableInspection
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@TestApplication
@TestServiceKinds(None, TsKotlin, TsKotlinLs, TsGoProxy)
class Angular2CssHighlightingTest(serviceKind: TypeScriptServiceKind) {

  private val angular: Angular2Fixture by angular2Fixture("css/highlighting", serviceKind)

  @Test
  fun testCssAmpersandSelector() = checkHighlighting()

  @Test
  fun testLessParentSelector() = checkHighlighting(extension = "less")

  @Test
  fun testPcssAmpersand() = checkHighlighting(extension = "pcss")

  @Test
  fun testHostBindingClassBindingUnused() = checkHighlighting(Angular2TestModule.ANGULAR_CORE_17_3_0, extension = "ts")

  @Test
  fun testHostBindingClassAttributeUnused() = checkHighlighting(Angular2TestModule.ANGULAR_CORE_17_3_0, extension = "ts")

  @Test
  fun testHostBindingDecoratorClassUnused() = checkHighlighting(Angular2TestModule.ANGULAR_CORE_17_3_0, extension = "ts")

  @Test
  fun testScssUseNodeModulesInlineStyles() = checkInlineStylesImports()

  @Test
  fun testScssTildeImportInlineStyles() = checkInlineStylesImports()

  @Test
  fun testLessTildeImportInlineStyles() = checkInlineStylesImports()

  @BeforeEach
  fun setUp() {
    angular.fixture.enableInspections(CssUnusedSymbolInspection())
  }

  private fun checkHighlighting(
    vararg modules: Angular2TestModule,
    extension: String = "css",
  ) {
    angular.doHighlightingTest(*modules, configureFileName = "${angular.testName}.$extension")
  }

  private fun checkInlineStylesImports() {
    angular.doHighlightingTest(dir = true, configureFileName = "src/app/app.component.ts",
                       inspections = listOf(CssUnknownTargetInspection::class.java, SassScssUnresolvedMixinInspection::class.java,
                                            SassScssUnresolvedVariableInspection::class.java))
  }
}
