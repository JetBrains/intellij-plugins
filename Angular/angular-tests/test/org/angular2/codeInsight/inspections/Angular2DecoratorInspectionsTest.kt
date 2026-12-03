// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.inspections

import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.openapi.application.EDT
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.polySymbols.testFramework.moveToOffsetBySignature
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.RegistryKey
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.util.FileContentUtilCore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.angular2.Angular2TestModule
import org.angular2.Angular2TestModule.Companion.configureDependencies
import org.angular2.Angular2TestUtil
import org.angular2.inspections.AngularIncorrectTemplateDefinitionInspection
import org.angular2.inspections.AngularInvalidEntryComponentInspection
import org.angular2.inspections.AngularInvalidImportedOrDeclaredSymbolInspection
import org.angular2.inspections.AngularInvalidSelectorInspection
import org.angular2.inspections.AngularMissingOrInvalidDeclarationInModuleInspection
import org.angular2.inspections.AngularNonStandaloneComponentImportsInspection
import org.angular2.inspections.AngularRecursiveModuleImportExportInspection
import org.angular2.inspections.AngularUndefinedModuleExportInspection
import org.angular2.inspections.AngularUnusedComponentImportInspection
import org.angular2.lang.Angular2Bundle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/**
 * @see Angular2TsInspectionsTest
 *
 * @see Angular2TemplateInspectionsTest
 */
@TestApplication
@RegistryKey(key = "ast.loading.filter", value = "true")
class Angular2DecoratorInspectionsTest {
  private val projectFixture = codeInsightProjectFixture()
  private val myFixture by codeInsightFixture(projectFixture)

  @BeforeEach
  fun setUp() {
    myFixture.testDataPath = getTestDataPath()
  }

  private fun getTestDataPath(): String {
    return Angular2TestUtil.getBaseTestDataPath() + "inspections/decorator"
  }

  @Test
  fun testComponentTemplateProperty1(): Unit = timeoutRunBlocking {
    doTest(1, "@Component({<caret>})", "Add 'template' property", AngularIncorrectTemplateDefinitionInspection::class.java,
           "component-template-property.ts")
  }

  @Test
  fun testComponentTemplateProperty2(): Unit = timeoutRunBlocking {
    doTest(2, "@Component({<caret>})", "Add 'templateUrl' property", AngularIncorrectTemplateDefinitionInspection::class.java,
           "component-template-property.ts")
  }

  @Test
  fun testComponentTemplateProperty3(): Unit = timeoutRunBlocking {
    doTest(3, "template<caret>: \"foo\"", "Remove 'template' property", AngularIncorrectTemplateDefinitionInspection::class.java,
           "component-template-property.ts")
  }

  @Test
  fun testComponentTemplateProperty4(): Unit = timeoutRunBlocking {
    doTest(4, "templateUrl<caret>: \"bar\"", "Remove 'templateUrl' property", AngularIncorrectTemplateDefinitionInspection::class.java,
           "component-template-property.ts")
  }

  @Test
  fun testDirectiveSelector(): Unit = timeoutRunBlocking {
    doTest(1, "outputs: <caret>", "Add 'selector' property", AngularInvalidSelectorInspection::class.java,
           "directive-selector.ts")
  }

  @Test
  fun testDeclarationMembershipInModule(): Unit = timeoutRunBlocking {
    doTest(AngularMissingOrInvalidDeclarationInModuleInspection::class.java,
           "declaration-membership-in-module.ts")
  }

  @Test
  fun testDeclarationMembershipInModule2(): Unit = timeoutRunBlocking {
    doTest(1, "Com<caret>ponent2", "Make Component2 standalone", AngularMissingOrInvalidDeclarationInModuleInspection::class.java,
           "declaration-membership-in-module.2a.ts", "declaration-membership-in-module.2b.ts")
  }

  @Test
  fun testDeclarationMembershipInModuleSpecFile(): Unit = timeoutRunBlocking {
    doTest(AngularMissingOrInvalidDeclarationInModuleInspection::class.java,
           "app.component.check.ts")
  }

  @Test
  fun testModuleEntityTypeMismatch(): Unit = timeoutRunBlocking {
    doTest(AngularInvalidImportedOrDeclaredSymbolInspection::class.java,
           "module-entity-type-mismatch.ts")
  }

  @Test
  fun testModuleEntityTypeMismatch1a(): Unit = timeoutRunBlocking {
    doTest(1, "Com<caret>ponent1, //import a", "Make Component1 standalone", AngularInvalidImportedOrDeclaredSymbolInspection::class.java,
           "module-entity-type-mismatch.ts")
  }

  @Test
  fun testModuleEntityTypeMismatch1b(): Unit = timeoutRunBlocking {
    doTest(1, "Com<caret>ponent1, //import b", "Make Component1 standalone", AngularInvalidImportedOrDeclaredSymbolInspection::class.java,
           "module-entity-type-mismatch.ts")
  }

  @Test
  fun testModuleEntityTypeMismatch2a(): Unit = timeoutRunBlocking {
    doTest(2, "Dir<caret>ective1, //import a", "Make Directive1 standalone", AngularInvalidImportedOrDeclaredSymbolInspection::class.java,
           "module-entity-type-mismatch.ts")
  }

  @Test
  fun testModuleEntityTypeMismatch2b(): Unit = timeoutRunBlocking {
    doTest(2, "Dir<caret>ective1, //import b", "Make Directive1 standalone", AngularInvalidImportedOrDeclaredSymbolInspection::class.java,
           "module-entity-type-mismatch.ts")
  }

  @Test
  fun testModuleEntityTypeMismatch3a(): Unit = timeoutRunBlocking {
    doTest(3, "Pi<caret>pe1, //import a", "Make Pipe1 standalone", AngularInvalidImportedOrDeclaredSymbolInspection::class.java,
           "module-entity-type-mismatch.ts")
  }

  @Test
  fun testModuleEntityTypeMismatch3b(): Unit = timeoutRunBlocking {
    doTest(3, "Pi<caret>pe1, //import b", "Make Pipe1 standalone", AngularInvalidImportedOrDeclaredSymbolInspection::class.java,
           "module-entity-type-mismatch.ts")
  }

  @Test
  fun testModuleEntityTypeMismatch4(): Unit = timeoutRunBlocking {
    doTest(4,
           "Com<caret>ponentStandalone, // move",
           "Import ComponentStandalone instead",
           AngularInvalidImportedOrDeclaredSymbolInspection::class.java,
           "module-entity-type-mismatch.ts")
  }

  @Test
  fun testModuleEntityTypeMismatch5(): Unit = timeoutRunBlocking {
    doTest(5,
           "Dir<caret>ectiveStandalone, // move",
           "Import DirectiveStandalone instead",
           AngularInvalidImportedOrDeclaredSymbolInspection::class.java,
           "module-entity-type-mismatch.ts")
  }

  @Test
  fun testModuleEntityTypeMismatch6(): Unit = timeoutRunBlocking {
    doTest(6,
           "Pi<caret>peStandalone, // move",
           "Import PipeStandalone instead",
           AngularInvalidImportedOrDeclaredSymbolInspection::class.java,
           "module-entity-type-mismatch.ts")
  }

  @Test
  fun testModuleEntityTypeMismatch7(): Unit = timeoutRunBlocking {
    doTest(7,
           "Com<caret>ponentStandalone, // move",
           "Make ComponentStandalone non-standalone",
           AngularInvalidImportedOrDeclaredSymbolInspection::class.java,
           "module-entity-type-mismatch.ts")
  }

  @Test
  fun testModuleEntityTypeMismatch8(): Unit = timeoutRunBlocking {
    doTest(8,
           "Dir<caret>ectiveStandalone, // move",
           "Make DirectiveStandalone non-standalone",
           AngularInvalidImportedOrDeclaredSymbolInspection::class.java,
           "module-entity-type-mismatch.ts")
  }

  @Test
  fun testModuleEntityTypeMismatchNg19(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_CORE_19_2_0)
    doTest(AngularInvalidImportedOrDeclaredSymbolInspection::class.java,
           "module-entity-type-mismatch-ng19.ts")
  }

  @Test
  fun testModuleEntityTypeMismatchNg19_1a(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_CORE_19_2_0)
    doTest(1, "Com<caret>ponentNonStandalone, //import a", "Make ComponentNonStandalone standalone",
           AngularInvalidImportedOrDeclaredSymbolInspection::class.java,
           "module-entity-type-mismatch-ng19.ts")
  }

  @Test
  fun testModuleEntityTypeMismatchNg19_1b(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_CORE_19_2_0)
    doTest(1, "Com<caret>ponentNonStandalone, //import b", "Make ComponentNonStandalone standalone",
           AngularInvalidImportedOrDeclaredSymbolInspection::class.java,
           "module-entity-type-mismatch-ng19.ts")
  }

  @Test
  fun testModuleEntityTypeMismatchNg19_2(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_CORE_19_2_0)
    doTest(2, "Com<caret>ponent1, // move", "Import Component1 instead",
           AngularInvalidImportedOrDeclaredSymbolInspection::class.java,
           "module-entity-type-mismatch-ng19.ts")
  }

  @Test
  fun testModuleEntityTypeMismatchNg19_3(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_CORE_19_2_0)
    doTest(3, "Com<caret>ponent1, // move", "Make Component1 non-standalone",
           AngularInvalidImportedOrDeclaredSymbolInspection::class.java,
           "module-entity-type-mismatch-ng19.ts")
  }

  @Test
  fun testModuleEntityTypeMismatchNg19_4(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_CORE_19_2_0)
    doTest(4, "Dire<caret>ctive1, // move", "Make Directive1 non-standalone",
           AngularInvalidImportedOrDeclaredSymbolInspection::class.java,
           "module-entity-type-mismatch-ng19.ts")
  }

  @Test
  fun testRecursiveImportExport(): Unit = timeoutRunBlocking {
    doTest(AngularRecursiveModuleImportExportInspection::class.java,
           "recursive-import-export.a.ts", "recursive-import-export.b.ts")
  }

  @Test
  fun testRecursiveImportExportForwardRef(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_CORE_19_2_0)
    doTest(1, "[Parent<caret>Component]", Angular2Bundle.message("angular.quickfix.wrap-with-forwardRef.family"),
           AngularRecursiveModuleImportExportInspection::class.java,
           "recursive-import-export-forward-ref.ts")
  }

  @Test
  fun testUndeclaredExport(): Unit = timeoutRunBlocking {
    doTest(AngularUndefinedModuleExportInspection::class.java,
           "undeclared-export.ts")
  }

  @Test
  fun testInvalidEntryComponent(): Unit = timeoutRunBlocking {
    doTest(AngularInvalidEntryComponentInspection::class.java,
           "invalid-entry-component.ts")
  }

  @Test
  fun testNotModuleSameLineOtherFile(): Unit = timeoutRunBlocking {
    doTest(AngularInvalidImportedOrDeclaredSymbolInspection::class.java,
           "not-module-same-line-other-file.a.ts",
           "not-module-same-line-other-file.b.ts")
  }

  @Test
  fun testImportsInNonStandaloneComponent1(): Unit = timeoutRunBlocking {
    doTest(1, "impo<caret>rts: [", "Make Component standalone", AngularNonStandaloneComponentImportsInspection::class.java,
           "non-standalone-component-imports-inspections.ts")
  }

  @Test
  fun testImportsInNonStandaloneComponent2(): Unit = timeoutRunBlocking {
    doTest(2, "impo<caret>rts: [", "Remove 'imports' property", AngularNonStandaloneComponentImportsInspection::class.java,
           "non-standalone-component-imports-inspections.ts")
  }

  @Test
  fun testUnusedImportsInStandaloneComponent1(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_CORE_17_3_0, Angular2TestModule.ANGULAR_COMMON_17_3_0)
    doTest(1, "imports: [\n    Async<caret>Pipe,\n",
           "Remove 'AsyncPipe' import", AngularUnusedComponentImportInspection::class.java,
           "unused-imports-in-standalone-component.ts", "unused-imports-in-standalone-component.html")
  }

  @Test
  fun testUnusedImportsInStandaloneComponent2(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_CORE_17_3_0, Angular2TestModule.ANGULAR_COMMON_17_3_0)
    doTest(2, "UNUSED_PSEUDO_MODULE, //no-spread\n    Ng<caret>If,",
           "Remove 'NgIf' import", AngularUnusedComponentImportInspection::class.java,
           "unused-imports-in-standalone-component.ts", "unused-imports-in-standalone-component.html")
  }

  @Test
  fun testUnusedImportsInStandaloneComponent3(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_CORE_17_3_0, Angular2TestModule.ANGULAR_COMMON_17_3_0)
    doTest(3, "UNUSED_<caret>PSEUDO_MODULE, //no-spread",
           "Remove 'UNUSED_PSEUDO_MODULE' import", AngularUnusedComponentImportInspection::class.java,
           "unused-imports-in-standalone-component.ts", "unused-imports-in-standalone-component.html")
  }

  @Test
  fun testUnusedImportsInStandaloneComponent4(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_CORE_17_3_0, Angular2TestModule.ANGULAR_COMMON_17_3_0)
    doTest(4, "...UNUSED_<caret>PSEUDO_MODULE, //spread\n",
           "Remove 'UNUSED_PSEUDO_MODULE' import", AngularUnusedComponentImportInspection::class.java,
           "unused-imports-in-standalone-component.ts", "unused-imports-in-standalone-component.html")
  }

  @Test
  fun testUnusedImportsAfterTemplateReparse(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_CORE_17_3_0, Angular2TestModule.ANGULAR_COMMON_17_3_0)
    doTest(AngularUnusedComponentImportInspection::class.java,
           "unused-imports-in-standalone-component.ts", "unused-imports-in-standalone-component.html")
    val highlightsBefore = myFixture.doHighlighting().map { it.description }
    val templateFile = myFixture.tempDirFixture.getFile("unused-imports-in-standalone-component.html")!!
    FileContentUtilCore.reparseFiles(templateFile)
    assertEquals(highlightsBefore, myFixture.doHighlighting().map { it.description })
  }

  @Test
  fun testUnusedImportsInStandaloneComponentStructuralDirectives(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_CORE_17_3_0, Angular2TestModule.ANGULAR_COMMON_17_3_0)
    doTest(AngularUnusedComponentImportInspection::class.java,
           "unused-imports-in-standalone-component-structural-directives.ts")
  }

  @Test
  fun testUnusedImportsPipeWithInheritedTransform(): Unit = timeoutRunBlocking {
    doTest(AngularUnusedComponentImportInspection::class.java,
           "unused-imports-pipe-with-inherited-transform.ts")
  }

  @Test
  fun testUnusedImportsInUnknownTemplate(): Unit = timeoutRunBlocking {
    doTest(AngularUnusedComponentImportInspection::class.java,
           "unused-imports-in-unknown-template.ts")
  }

  @Test
  fun testUnusedImportsMultipleComponentsSameTemplate(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_CORE_19_2_0)
    doTest(AngularUnusedComponentImportInspection::class.java,
           "unused-imports-multiple-components-same-template.ts",
           "unused-imports-multiple-components-same-template.html")
  }

  @Test
  fun testUnusedImportsInPug(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_CORE_19_2_0, Angular2TestModule.ANGULAR_COMMON_19_2_0)
    doTest(AngularUnusedComponentImportInspection::class.java,
           "unused-imports-in-pug.ts",
           "unused-imports-in-pug.pug")
  }

  @Test
  fun testInspectionsNonAngular(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(AngularIncorrectTemplateDefinitionInspection::class.java,
                                AngularInvalidSelectorInspection::class.java,
                                AngularMissingOrInvalidDeclarationInModuleInspection::class.java,
                                AngularInvalidImportedOrDeclaredSymbolInspection::class.java,
                                AngularRecursiveModuleImportExportInspection::class.java,
                                AngularUndefinedModuleExportInspection::class.java,
                                AngularInvalidEntryComponentInspection::class.java,
                                AngularNonStandaloneComponentImportsInspection::class.java,
                                AngularInvalidImportedOrDeclaredSymbolInspection::class.java)
    myFixture.configureByFiles("non-angular.a.ts", "non-angular.b.ts", "package.json")
    myFixture.checkHighlighting()
  }

  private suspend fun doTest(
    inspection: Class<out LocalInspectionTool>,
    vararg files: String,
  ) {
    doTest(1, null, null, inspection, *files)
  }

  private suspend fun doTest(
    testNr: Int,
    location: String?,
    quickFixName: String?,
    inspection: Class<out LocalInspectionTool>,
    vararg files: String,
  ) {
    myFixture.enableInspections(inspection)
    if (myFixture.tempDirFixture.getFile("package.json") == null)
      myFixture.configureByFiles("package.json")
    myFixture.configureByFiles(*files)
    myFixture.checkHighlighting()
    if (location == null || quickFixName == null) {
      return
    }
    withContext(Dispatchers.EDT) {
      myFixture.moveToOffsetBySignature(location)
      myFixture.launchAction(myFixture.findSingleIntention(quickFixName))
    }
    val lastDot = files[0].lastIndexOf('.')
    myFixture.checkResultByFile(files[0].substring(0, lastDot) + ".after" + testNr + files[0].substring(lastDot))
  }
}
