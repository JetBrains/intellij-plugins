package org.angular2.codeInsight

import com.intellij.lang.injection.InjectedLanguageManager
import com.intellij.polySymbols.testFramework.PolySymbolsTestConfigurator
import com.intellij.polySymbols.testFramework.checkDocumentationAtCaret
import com.intellij.testFramework.fixtures.CodeInsightTestFixture
import com.intellij.testFramework.junit5.TestApplication
import org.angular2.Angular2Fixture
import org.angular2.Angular2TestModule
import org.angular2.Angular2TestModule.ANGULAR_CORE_20_1_4
import org.angular2.Angular2TestModule.NGRX_SIGNALS_20_1_0
import org.angular2.Angular2TestModule.RXJS_7_8_1
import org.angular2.Angular2TsConfigFile
import org.angular2.SkipTsKotlin5Ls
import org.angular2.SkipTsKotlinLs
import org.angular2.TestServiceKinds
import org.angular2.TypeScriptServiceKind
import org.angular2.TypeScriptServiceKind.TsGoProxy
import org.angular2.TypeScriptServiceKind.TsKotlin
import org.angular2.TypeScriptServiceKind.TsKotlin5
import org.angular2.TypeScriptServiceKind.TsKotlin5Ls
import org.angular2.TypeScriptServiceKind.TsKotlinLs
import org.angular2.TypeScriptServiceKind.TsNode
import org.angular2.angular2Fixture
import org.junit.jupiter.api.Test
import java.io.File

@TestApplication
@TestServiceKinds(TsNode, TsKotlin, TsKotlinLs, TsKotlin5, TsKotlin5Ls, TsGoProxy)
class Angular2DocumentationTest(serviceKind: TypeScriptServiceKind) {

  private val angular: Angular2Fixture by angular2Fixture("documentation", serviceKind)

  @Test
  fun testTagName() = doTestWithDeps()

  @Test
  fun testSimpleInput() = doTestWithDeps()

  @Test
  fun testSimpleInputBinding() = doTestWithDeps()

  @Test
  fun testSimpleOutputBinding() = doTestWithDeps()

  @Test
  fun testSimpleBananaBox() = doTestWithDeps()

  /**
   * TODO: TSKotlin 7.x and 5.x do not resolve the imports of the Kolar service script of a TypeScript file, for example `./deps/ng_if` here.
   *   The program treats a TypeScript file as disk-sourced, so it takes the imports from the IDE index of the original file.
   */
  @Test
  @SkipTsKotlinLs
  @SkipTsKotlin5Ls
  fun testDirectiveWithMatchingInput() = doTestWithDeps(useConfig = true)

  @Test
  fun testDirectiveWithoutMatchingInput() = doTestWithDeps()

  @Test
  fun testGlobalAttribute() = doTestWithDeps()

  @Test
  fun testFieldWithoutDocs() = doTestWithDeps()

  @Test
  fun testFieldWithDocsPrivate() = doTestWithDeps(useConfig = true)

  @Test
  fun testExtendedEventKey() = doTestWithDeps()

  @Test
  fun testCdkNoDataRow() = doTest(Angular2TestModule.ANGULAR_CDK_14_2_0, ext = "html")

  @Test
  fun testCdkNoDataRowNotImported() = doTest(Angular2TestModule.ANGULAR_CDK_14_2_0, ext = "html",
                                             additionalFiles = listOf("${angular.testName}.ts"))

  @Test
  fun testComponentDecorator() = doTest(Angular2TestModule.ANGULAR_CORE_16_2_8)

  @Test
  fun testUnknownDirective() = doTestWithDeps()

  @Test
  fun testDirectiveInputNoDoc() = doTest()

  @Test
  fun testDirectiveInOutNoDoc() = doTest(Angular2TestModule.ANGULAR_CORE_15_1_5,
                                         Angular2TestModule.ANGULAR_COMMON_15_1_5)

  @Test
  fun testDirectiveNoDocInOutDoc() = doTest(Angular2TestModule.ANGULAR_CORE_15_1_5,
                                            Angular2TestModule.ANGULAR_COMMON_15_1_5)

  @Test
  fun testDirectiveInOutMixedDoc() = doTest(Angular2TestModule.ANGULAR_CORE_15_1_5,
                                            Angular2TestModule.ANGULAR_COMMON_15_1_5)

  @Test
  fun testDirectiveWithGenerics() = doTest(Angular2TestModule.ANGULAR_CORE_15_1_5,
                                           Angular2TestModule.ANGULAR_COMMON_15_1_5,
                                           configurators = listOf(Angular2TsConfigFile()))

  @Test
  fun testStructuralDirectiveWithGenerics() = doTest(Angular2TestModule.ANGULAR_CORE_15_1_5,
                                                     Angular2TestModule.ANGULAR_COMMON_15_1_5,
                                                     configurators = listOf(Angular2TsConfigFile()))

  @Test
  fun testHostDirectiveMappedInput() = doTest()

  @Test
  fun testWritableSignal() = doTest(Angular2TestModule.ANGULAR_CORE_16_2_8,
                                    Angular2TestModule.ANGULAR_COMMON_16_2_8)

  @Test
  fun testWritableSignalCall() = doTest(Angular2TestModule.ANGULAR_CORE_16_2_8,
                                        Angular2TestModule.ANGULAR_COMMON_16_2_8,
                                        configurators = listOf(Angular2TsConfigFile()))

  @Test
  fun testSignal() = doTest(Angular2TestModule.ANGULAR_CORE_16_2_8,
                            Angular2TestModule.ANGULAR_COMMON_16_2_8)

  @Test
  fun testSignalCall() = doTest(Angular2TestModule.ANGULAR_CORE_16_2_8,
                                Angular2TestModule.ANGULAR_COMMON_16_2_8)

  @Test
  fun testBlock() = doTest(Angular2TestModule.ANGULAR_CORE_17_3_0,
                           Angular2TestModule.ANGULAR_COMMON_17_3_0,
                           ext = "html")

  @Test
  fun testSecondaryBlock() = doTest(Angular2TestModule.ANGULAR_CORE_17_3_0,
                                    Angular2TestModule.ANGULAR_COMMON_17_3_0,
                                    ext = "html")

  @Test
  fun testBlockParameter() = doTest(Angular2TestModule.ANGULAR_CORE_17_3_0,
                                    ext = "html")

  @Test
  fun testForBlockImplicitVariableInLet() = doTest(Angular2TestModule.ANGULAR_CORE_17_3_0,
                                                   ext = "html")

  @Test
  fun testForBlockImplicitVariableInExpr() = doTest(Angular2TestModule.ANGULAR_CORE_17_3_0,
                                                    ext = "html")

  @Test
  fun testDeferBlockPrefetchOn() = doTest(Angular2TestModule.ANGULAR_CORE_17_3_0, ext = "html")

  @Test
  fun testDeferBlockOnTrigger() = doTest(Angular2TestModule.ANGULAR_CORE_17_3_0, ext = "html")

  @Test
  fun testDeferBlockHydrate() = doTest(Angular2TestModule.ANGULAR_CORE_19_2_0, ext = "html")

  @Test
  fun testDeferBlockHydrateNever() = doTest(Angular2TestModule.ANGULAR_CORE_19_2_0, ext = "html")

  @Test
  fun testDefaultValueJSDoc() = doTest()

  @Test
  fun testUnknownNgClass() = doTest()

  @Test
  fun testSignalStore() = doTest(ANGULAR_CORE_20_1_4, NGRX_SIGNALS_20_1_0,
                                 configurators = listOf(Angular2TsConfigFile()))

  @Test
  fun testAriaProperty() = doTest(ANGULAR_CORE_20_1_4, ext = "html")

  @Test
  fun testAriaPropertyAlias() = doTest(ANGULAR_CORE_20_1_4, ext = "html")

  @Test
  fun testComponentLifecycleHook() = doTest(ANGULAR_CORE_20_1_4, ext = "ts")

  @Test
  fun testIonicLifecycleHook() = doTest(ANGULAR_CORE_20_1_4, Angular2TestModule.IONIC_ANGULAR_8_4_3, ext = "ts")

  @Test
  fun testRxjsOperator() = doTest(ANGULAR_CORE_20_1_4, RXJS_7_8_1, ext = "ts")

  private fun doTestWithDeps(useConfig: Boolean = false) {
    angular.doConfiguredTest(Angular2TestModule.ANGULAR_CORE_16_2_8,
                     additionalFiles = listOf("deps/list-item.component.ts", "deps/ng_for_of.ts", "deps/ng_if.ts", "deps/dir.ts",
                                              "deps/ng_plural.ts", "deps/module.ts"),
                     configureFile = false,
                     configurators = if (useConfig) listOf(Angular2TsConfigFile()) else emptyList()) {
      configureByText("component.ts", """
        import {Component} from "@angular/core";
        import {Module} from "./deps/module"

        @Component({
         standalone: true,
         templateUrl: "./${angular.testName}.html",
         imports: [Module]
        })
        class MyComponent {
        }
      """.trimIndent())
      configureByFile("${angular.testName}.html")
      checkDocumentationAtCaret(fileSuffix = calculateFileSuffix())
    }
  }

  private fun doTest(
    vararg modules: Angular2TestModule,
    ext: String = "ts",
    additionalFiles: List<String> = emptyList(),
    configurators: List<PolySymbolsTestConfigurator> = emptyList(),
  ) {
    angular.doConfiguredTest(modules = modules, extension = ext, additionalFiles = additionalFiles, configurators = configurators) {
      checkDocumentationAtCaret(fileSuffix = calculateFileSuffix())
    }
  }

  private fun CodeInsightTestFixture.calculateFileSuffix(): String {
    val fileName = InjectedLanguageManager.getInstance(project).getTopLevelFile(file).virtualFile.nameWithoutExtension
    return angular.serviceKindInfixes.firstOrNull { infix -> File("${angular.testDataPath}/$fileName.expected.$infix.html").exists() }
             ?.let { ".expected.$it" } ?: ".expected"
  }
}
