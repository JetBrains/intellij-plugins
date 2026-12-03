// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.inspections

import com.intellij.codeInsight.intention.impl.ShowIntentionActionsHandler
import com.intellij.lang.ecmascript6.psi.impl.JSImportsCoroutineScope
import com.intellij.lang.javascript.TypeScriptTestUtil
import com.intellij.lang.javascript.modules.imports.JSImportAction
import com.intellij.lang.typescript.inspections.TypeScriptUnresolvedReferenceInspection
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.util.Disposer
import com.intellij.polySymbols.testFramework.PolySymbolsTestConfigurator
import com.intellij.polySymbols.testFramework.checkListByFile
import com.intellij.polySymbols.testFramework.moveToOffsetBySignature
import com.intellij.psi.PsiFile
import com.intellij.psi.impl.source.tree.injected.InjectedLanguageEditorUtil
import com.intellij.psi.util.PsiUtilBase
import com.intellij.testFramework.IndexingTestUtil.Companion.waitUntilIndexesAreReady
import com.intellij.testFramework.PsiTestUtil
import com.intellij.testFramework.fixtures.CodeInsightTestFixture
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.runInEdtAndWait
import com.intellij.testFramework.utils.coroutines.waitCoroutinesBlocking
import org.angular2.Angular2Fixture
import org.angular2.Angular2TestModule
import org.angular2.TestServiceKinds
import org.angular2.TypeScriptServiceKind
import org.angular2.TypeScriptServiceKind.TsGoProxy
import org.angular2.TypeScriptServiceKind.TsKotlin
import org.angular2.TypeScriptServiceKind.TsKotlinLs
import org.angular2.TypeScriptServiceKind.TsNode
import org.angular2.angular2Fixture
import org.angular2.inspections.AngularInvalidTemplateReferenceVariableInspection
import org.angular2.inspections.AngularUndefinedBindingInspection
import org.angular2.inspections.AngularUndefinedTagInspection
import org.angular2.inspections.AngularUnresolvedPipeInspection
import org.angular2.inspections.quickfixes.Angular2FixesFactory
import org.junit.jupiter.api.Test
import java.io.IOException

/**
 * Also tests completion InsertHandlers.
 */
@TestApplication
@TestServiceKinds(TsNode, TsKotlin, TsKotlinLs, TsGoProxy)
class Angular2NgModuleImportQuickFixesTest(serviceKind: TypeScriptServiceKind) {

  private val angular: Angular2Fixture by angular2Fixture("inspections/ngModuleImport", serviceKind)

  @Test
  fun testNgFor() {
    doMultiFileTest("angular-commons",
                    "test.html",
                    "*ng<caret>For",
                    "Import CommonModule",
                    "CommonModule - \"@angular/common\"",
                    modules = ANGULAR_13)
  }

  @Test
  fun testNgForCompletion() {
    doCompletionTest("angular-commons",
                     "test.html",
                     "*ngFor=\"let item of items\"",
                     "*ngFo\nlet item of items",
                     "CommonModule - \"@angular/common\"",
                     modules = ANGULAR_13)
  }

  @Test
  fun testNgClass() {
    doMultiFileTest("angular-commons",
                    "test.html",
                    "[ng<caret>Class]",
                    "Import CommonModule",
                    "CommonModule - \"@angular/common\"",
                    modules = ANGULAR_13)
  }

  @Test
  fun testNgClassCompletion() {
    doCompletionTest("angular-commons",
                     "test.html",
                     "[ngClass]=\"'my'\"",
                     "[ngCl\n'my'",
                     "CommonModule - \"@angular/common\"",
                     modules = ANGULAR_13)
  }

  @Test
  fun testLowercasePipe() {
    doMultiFileTest("angular-commons",
                    "test.html",
                    "lower<caret>case",
                    "Import CommonModule",
                    "CommonModule - \"@angular/common\"",
                    modules = ANGULAR_13)
  }

  @Test
  fun testLowercasePipeCompletion() {
    doCompletionTest("angular-commons",
                     "test.html",
                     "lowercase",
                     "lo\n",
                     "CommonModule - \"@angular/common\"",
                     modules = ANGULAR_13)
  }

  @Test
  fun testImportDirective() {
    doMultiFileTest("test.html",
                    "Import Module2")
  }

  @Test
  fun testImportDirectiveCompletion() {
    doTagCompletionTest("test.html", "Module2 - \"./module2\"")
  }

  @Test
  fun testUndeclaredDirective() {
    doMultiFileTest("test.html",
                    "Declare MyDirective in MyModule")
  }

  @Test
  fun testUndeclaredDirectiveCompletion() {
    doTagCompletionTest("test.html", "MyModule - \"./module\"")
  }

  @Test
  fun testUndeclaredDirectiveDifferentModule() {
    doMultiFileTest("test.html",
                    "Declare MyDirective in Angular module",
                    "Module2 - \"./module2\"")
  }

  @Test
  fun testUndeclaredDirectiveDifferentModuleCompletion() {
    doTagCompletionTest("test.html",
                        "Module2 - \"./module2\"")
  }

  @Test
  fun testNotExportedDirectiveNoModuleImport() {
    doMultiFileTest("test.html",
                    "Export MyDirective")
  }

  @Test
  fun testNotExportedDirectiveNoModuleImportCompletion() {
    doTagCompletionTest("test.html", null)
  }

  @Test
  fun testNotExportedDirectiveSingleModuleImport() {
    doMultiFileTest("test.html",
                    "Export MyDirective")
  }

  @Test
  fun testNotExportedDirectiveSingleModuleImportCompletion() {
    doTagCompletionTest("test.html", "Module2 - \"./module2\"")
  }

  @Test
  fun testNotExportedDirectiveMultiModuleImport() {
    doMultiFileTest("test.html",
                    "Export MyDirective",
                    "Module3 - \"./module3\"")
  }

  @Test
  fun testNotExportedDirectiveMultiModuleImportCompletion() {
    doTagCompletionTest("test.html",
                        "Module3 - \"./module3\"")
  }

  @Test
  fun testInlineTemplate() {
    doMultiFileTest("component.ts",
                    "Declare MyDirective in MyModule")
  }

  @Test
  fun testInlineTemplateCompletion() {
    doTagCompletionTest("component.ts", "MyModule - \"./module\"")
  }

  @Test
  fun testFormsModule1() {
    doMultiFileTest("formsModule",
                    "test.html",
                    "[ngValue<caret>]",
                    "Import Angular entity...",
                    "FormsModule - \"@angular/forms\"")
  }

  @Test
  fun testFormsModule2() {
    doMultiFileTest("formsModule",
                    "test.html",
                    "ng<caret>Model",
                    "Import Angular entity...",
                    "FormsModule - \"@angular/forms\"")
  }

  @Test
  fun testFormsModule3() {
    doMultiFileTest("formsModule",
                    "test.html",
                    "[ng<caret>Model]",
                    "Import FormsModule",
                    null,
                    checkQuickFixList = true)
  }

  @Test
  fun testFormsModule4() {
    doMultiFileTest("formsModule",
                    "test.html",
                    "[(ng<caret>Model)]",
                    "Import FormsModule",
                    null)
  }

  @Test
  fun testFormsModuleCompletion1() {
    doCompletionTest("formsModule",
                     "test.html",
                     "[ngValue]=\"foo\"",
                     "[ngVal\nfoo",
                     "FormsModule - \"@angular/forms\"")
  }

  @Test
  fun testFormsModuleCompletion2() {
    doCompletionTest("formsModule",
                     "test.html",
                     "ngModel ",
                     "ngMod\n ",
                     "FormsModule - \"@angular/forms\"")
  }

  @Test
  fun testFormsModuleCompletion3() {
    doCompletionTest("formsModule",
                     "test.html",
                     "[ngModel]=\"foo\"",
                     "[ngMod\nfoo",
                     "FormsModule - \"@angular/forms\"")
  }

  @Test
  fun testFormsModuleCompletion4() {
    doCompletionTest("formsModule",
                     "test.html",
                     "[(ngModel)]=\"foo\"",
                     "[(ngMod\nfoo",
                     "FormsModule - \"@angular/forms\"")
  }

  @Test
  fun testReactiveFormsModule1() {
    doMultiFileTest("reactiveFormsModule",
                    "test.html",
                    "[ngValue<caret>]",
                    "Import Angular entity...",
                    "ReactiveFormsModule - \"@angular/forms\"")
  }

  @Test
  fun testReactiveFormsModule2() {
    doMultiFileTest("reactiveFormsModule",
                    "test.html",
                    "ng<caret>Model",
                    "Import Angular entity...",
                    "ReactiveFormsModule - \"@angular/forms\"")
  }

  @Test
  fun testReactiveFormsModuleCompletion1() {
    doCompletionTest("reactiveFormsModule",
                     "test.html",
                     "[ngValue]=\"foo\"",
                     "[ngVal\nfoo",
                     "ReactiveFormsModule - \"@angular/forms\"")
  }

  @Test
  fun testReactiveFormsModuleCompletion2() {
    doCompletionTest("reactiveFormsModule",
                     "test.html",
                     "ngModel ",
                     "ngMod\n ",
                     "ReactiveFormsModule - \"@angular/forms\"")
  }

  @Test
  fun testLocalLib() {
    doMultiFileTest("src/app/app.component.html",
                    "Import MyLibModule") {
      excludeDistDir()
    }
  }

  @Test
  fun testLocalLibCompletion() {
    doCompletionTest("localLib", "src/app/app.component.html",
                     "lib-my-lib", "lib-my-l\n",
                     "MyLibModule - \"my-lib\"") {
      excludeDistDir()
    }
  }

  @Test
  fun testImportStandaloneComponentToStandaloneComponent() {
    doMultiFileTest("standaloneComponent",
                    "test.ts",
                    "app-<caret>standalone",
                    "Import StandaloneComponent",
                    "StandaloneComponent - \"./standalone.component\"")
  }

  @Test
  fun testImportStandalonePipeToStandaloneComponent() {
    doMultiFileTest("standalonePipe",
                    "test.ts",
                    "stand<caret>alone",
                    "Import StandalonePipe",
                    "StandalonePipe - \"./standalone.pipe\"")
  }

  @Test
  fun testImportStandaloneComponentToModule() {
    doMultiFileTest("standaloneComponentToModule",
                    "test.ts",
                    "app-<caret>standalone",
                    "Import StandaloneComponent",
                    "StandaloneComponent - \"./standalone.component\"")
  }

  @Test
  fun testImportStandaloneComponentImportModule() {
    doMultiFileTest("standaloneComponentImportModule",
                    "test.ts",
                    "app-<caret>classic",
                    "Import ClassicModule",
                    "ClassicModule - \"./classic\"")
  }

  @Test
  fun testLocalLibraryWithAlias() {
    doMultiFileTest("projects/demo/src/app/app.component.html",
                    "Import Lib1Module"
    )
  }

  @Test
  fun testSameFileStandaloneDirectiveToComponent() {
    doMultiFileTest("test.ts",
                    "Import TestDir"
    )
  }

  @Test
  fun testImportDirectiveFromInterpolationBinding() {
    doMultiFileTest("hero-search.component.html",
                    "Import RouterLink")
  }

  @Test
  fun testImportStandalonePseudoModuleToStandaloneComponent() {
    doMultiFileTest("standalonePseudoModule",
                    "check.html",
                    "<fo<caret>o>",
                    "Import FooComponent",
                    "FOO_COMPONENT_EXPORT_DECLARE_CONST_READ_ONLY - \"./foo\"",
                    expectedImports = setOf("FooComponent - \"./foo\"",
                                            "FOO_COMPONENT_EXPORT_DECLARE_CONST_READ_ONLY - \"./foo\"",
                                            "FOO_COMPONENT_EXPORT_DECLARE_CONST - \"./foo\"",
                                            "FOO_COMPONENT_EXPORT_CONST - \"./foo\"",
                                            "FOO_COMPONENT_EXPORT_CONST_AS_CONST - \"./foo\""))
  }

  @Test
  fun testLibComponent() {
    doMultiFileTest("app.component.ts",
                    "Import SharedComponent") {
      excludeDistDir()
    }
  }

  @Test
  fun testIonicStandaloneComponent() {
    doMultiFileTest("ionicStandaloneComponent",
                    "folder.page.html",
                    "<ion-<caret>content [f",
                    "Import Angular entity...",
                    "IonContent - \"@ionic/angular/standalone\"",
                    modules = arrayOf(
                      Angular2TestModule.ANGULAR_CORE_17_3_0,
                      Angular2TestModule.IONIC_ANGULAR_7_7_3
                    ),
                    expectedImports = setOf("IonContent - \"@ionic/angular/standalone\"",
                                            "IonicModule - \"@ionic/angular\"")
    )
  }

  @Test
  fun testImportFromCdk() {
    doMultiFileTest(
      testName = "importFromCdk",
      mainFile = "app.component.html",
      intention = "Import CdkVirtualScrollViewport",
      modules = arrayOf(
        Angular2TestModule.ANGULAR_CORE_19_2_0,
        Angular2TestModule.ANGULAR_CDK_19_2_11),
      signature = null,
      importName = null,
    )
  }

  private fun doMultiFileTest(
    mainFile: String,
    intention: String,
    importName: String? = null,
    configure: () -> Unit = {},
  ) {
    doMultiFileTest(angular.getTestName(true), mainFile, null,
                    intention, importName, configure = configure)
  }

  private fun doMultiFileTest(
    testName: String,
    mainFile: String,
    signature: String?,
    intention: String,
    importName: String?,
    modules: Array<out Angular2TestModule> = ANGULAR_16,
    checkQuickFixList: Boolean = false,
    expectedImports: Set<String> = emptySet(),
    configure: (() -> Unit)? = null,
  ) {
    initInspections()
    angular.doConfiguredTest(*modules, dir = true, dirName = testName, configureFileName = mainFile, checkResult = true,
                     configurators = buildConfiguratorsList(configure)) {
      setUpEditor(signature, importName, expectedImports)
      if (checkQuickFixList) {
        availableIntentions // load intentions
        val intentions = ShowIntentionActionsHandler.calcCachedIntentions(project, getHostEditor(), getHostFileAtCaret())
        checkListByFile((intentions.allActions.apply { retainAll(intentions.errorFixes + intentions.inspectionFixes) })
                                    .map { it.text },
                                  "$testName.quickFixes.txt", false)
      }
      launchAction(findSingleIntention(intention))
    }
  }

  private fun doTagCompletionTest(
    mainFile: String,
    importToSelect: String?,
  ) {
    doCompletionTest(angular.getTestName(true).removeSuffix("Completion"),
                     mainFile, "foo", "foo\n", importToSelect)
  }

  private fun doCompletionTest(
    testName: String,
    mainFile: String,
    toRemove: String,
    toType: String,
    importToSelect: String?,
    modules: Array<out Angular2TestModule> = ANGULAR_16,
    configure: (() -> Unit)? = null,
  ) {
    angular.doConfiguredTest(*modules, dir = true, dirName = testName, configureFileName = mainFile, checkResult = true,
                     configurators = buildConfiguratorsList(configure)) {
      setUpEditor("<caret>$toRemove", importToSelect, emptySet())
      editor.putUserData(Angular2FixesFactory.DECLARATION_TO_CHOOSE, "MyDirective")
      editor.selectionModel.setSelection(caretOffset, caretOffset + toRemove.length)
      type("\b")
      completeBasic()
      type(toType.substringBefore('\n') + "\n")
      // The import action keeps the PSI element of the completed binding. The text that the test types next replaces this element.
      waitCoroutinesBlocking(JSImportsCoroutineScope.get(project))
      type(toType.substringAfter('\n', ""))
    }
  }

  private fun buildConfiguratorsList(configure: (() -> Unit)? = null): List<PolySymbolsTestConfigurator> =
    if (configure != null)
      listOf(object : PolySymbolsTestConfigurator {
        override fun configure(fixture: CodeInsightTestFixture) {
          // The configurators run off the EDT, and the library update wait of excludeDistDir needs the EDT.
          runInEdtAndWait { configure() }
        }
      })
    else emptyList()

  @Throws(IOException::class)
  private fun setUpEditor(
    signature: String?, importName: String?, expectedImports: Set<String>,
  ) {
    if (signature != null) {
      angular.fixture.moveToOffsetBySignature(signature)
    }
    if (importName != null) {
      angular.fixture.editor.putUserData(JSImportAction.NAME_TO_IMPORT, importName)
    }
    if (expectedImports.isNotEmpty()) {
      angular.fixture.editor.putUserData(JSImportAction.EXPECTED_NAMES_TO_IMPORT, expectedImports)
    }
  }

  private fun excludeDistDir() {
    val dist = angular.fixture.findFileInTempDir("dist")!!
    val module = angular.module
    PsiTestUtil.addExcludedRoot(module, dist)
    waitUntilIndexesAreReady(module.project)
    TypeScriptTestUtil.waitForLibraryUpdate(angular.fixture)
    Disposer.register(angular.testRootDisposable) {
      PsiTestUtil.removeExcludedRoot(module, dist)
    }
  }

  private fun initInspections() {
    angular.fixture.enableInspections(
      AngularUndefinedBindingInspection::class.java,
      AngularUndefinedTagInspection::class.java,
      AngularInvalidTemplateReferenceVariableInspection::class.java,
      TypeScriptUnresolvedReferenceInspection::class.java,
      AngularUnresolvedPipeInspection::class.java,
    )
  }

  private fun getHostEditor(): Editor {
    return InjectedLanguageEditorUtil.getTopLevelEditor(angular.fixture.getEditor())
  }

  private fun getHostFileAtCaret(): PsiFile {
    return PsiUtilBase.getPsiFileInEditor(getHostEditor(), angular.project)!!
  }

  companion object {
    private val ANGULAR_13 = arrayOf(Angular2TestModule.ANGULAR_CORE_13_3_5, Angular2TestModule.ANGULAR_COMMON_13_3_5)
    private val ANGULAR_16 = arrayOf(Angular2TestModule.ANGULAR_CORE_16_2_8, Angular2TestModule.ANGULAR_COMMON_16_2_8,
                                     Angular2TestModule.ANGULAR_FORMS_16_2_8, Angular2TestModule.ANGULAR_ROUTER_16_2_8)

  }
}
