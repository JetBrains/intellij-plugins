// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.deprecated

import com.intellij.codeInspection.htmlInspections.HtmlUnknownAttributeInspection
import com.intellij.codeInspection.htmlInspections.HtmlUnknownTagInspection
import com.intellij.json.psi.impl.JsonFileImpl
import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.readAction
import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.openapi.util.io.FileUtil
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.polySymbols.testFramework.moveToOffsetBySignature
import com.intellij.polySymbols.testFramework.polySymbolAtCaret
import com.intellij.polySymbols.testFramework.resolvePolySymbolReference
import com.intellij.psi.PsiDirectory
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiElementVisitor
import com.intellij.psi.PsiFile
import com.intellij.psi.SingleRootFileViewProvider
import com.intellij.psi.impl.DebugUtil
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.fixtures.impl.CodeInsightTestFixtureImpl
import com.intellij.testFramework.junit5.RegistryKey
import com.intellij.testFramework.junit5.TestApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.angular2.Angular2TemplateInspectionsProvider
import org.angular2.Angular2TestModule
import org.angular2.Angular2TestModule.Companion.configureDependencies
import org.angular2.Angular2TestUtil
import org.angular2.entities.metadata.psi.Angular2MetadataNodeModule
import org.angular2.entities.metadata.psi.Angular2MetadataReference
import org.angular2.inspections.AngularAmbiguousComponentTagInspection
import org.angular2.inspections.AngularUndefinedBindingInspection
import org.angular2.inspections.AngularUndefinedTagInspection
import org.angular2.lang.metadata.MetadataJsonFileViewProviderFactory.MetadataFileViewProvider
import org.angular2.lang.metadata.psi.MetadataFileImpl
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.File

@Deprecated("Use test appropriate for IDE feature being tested - e.g. completion/resolve/highlighting ")
@TestApplication
@RegistryKey(key = "ast.loading.filter", value = "true")
class Angular2JsonModelTest {
  private val projectFixture = codeInsightProjectFixture()
  private val myFixture by codeInsightFixture(projectFixture)

  @BeforeEach
  fun setUp() {
    myFixture.testDataPath = getTestDataPath()
  }

  private fun resolveToPolySymbolSourceContext(signature: String): PsiElement {
    return runReadActionBlocking { myFixture.resolvePolySymbolReference(signature).psiContext!! }
  }

  private fun getTestDataPath(): String {
    return Angular2TestUtil.getBaseTestDataPath() + "deprecated/metadata-json"
  }

  @Test
  fun testMetadataJsonFileTypeBinary(): Unit = timeoutRunBlocking {
    val vFile = myFixture.copyFileToProject("common.metadata.json")
    myFixture.configureByFiles("package.json", "common.d.ts")
    val file = readAction { myFixture.getPsiManager().findFile(vFile)!! }
    assert(file.getViewProvider() is MetadataFileViewProvider)
    assert(file.getViewProvider().getAllFiles()[0] is MetadataFileImpl)
  }

  @Test
  fun testMetadataJsonFileTypeNormal(): Unit = timeoutRunBlocking {
    val file = myFixture.configureByFiles("common.metadata.json", "package.json")[0]
    assert(file is JsonFileImpl)
    assert(file.getViewProvider() is SingleRootFileViewProvider)
    assert(file.getViewProvider() !is MetadataFileViewProvider)
    assert(file.getViewProvider().getAllFiles()[0] is JsonFileImpl)
  }

  @Test
  fun testMetadataStubBuilding(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("package.json", "ng-zorro-antd.d.ts")
    testMetadataStubBuilding("ng-zorro-antd.metadata.json")
  }

  @Test
  fun testMetadataStubBuildingWithResolution(): Unit = timeoutRunBlocking {
    configureWithMetadataFiles("ant-design-icons-angular")
    myFixture.configureByFiles("ng-zorro-antd.d.ts", "nz-icon.directive.d.ts", "icon.directive.d.ts",
                               "nz-col.component.d.ts", "nz-form-control.component.d.ts")
    testMetadataStubBuilding("ng-zorro-antd.metadata.json", "ng-zorro-antd.metadata.resolved.psi.txt")
  }

  @Test
  fun testAgmCoreModuleStubBuilding(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("@agm-core/core.module.d.ts", "package.json")
    testMetadataStubBuilding("@agm-core/core.module.metadata.json")
  }

  @Test
  fun testFormsMetadataStubBuilding(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("package.json", "forms.d.ts")
    testMetadataStubBuilding("forms.metadata.json")
  }

  @Test
  fun testSyncFusionDropdownsMetadataStubBuilding(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("@syncfusion-ej2-angular-dropdowns/ej2-angular-dropdowns.d.ts", "package.json")
    testMetadataStubBuilding("@syncfusion-ej2-angular-dropdowns/ej2-angular-dropdowns.metadata.json")
  }

  @Test
  fun testNgxsLabsDispatchMetadataStubBuilding(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("ngxs-labs-dispatch.d.ts", "package.json")
    testMetadataStubBuilding("ngxs-labs-dispatch.metadata.json")
  }

  @Test
  fun testDirectiveAttributesMetadataStubBuilding(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("test-ng-attr.d.ts", "package.json")
    testMetadataStubBuilding("test-ng-attr.metadata.json")
  }

  @Test
  fun testSpreadOperatorMetadataStubBuilding(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("spread-operator/evo-ui-kit.d.ts", "package.json")
    testMetadataStubBuilding("spread-operator/evo-ui-kit.metadata.json")
  }

  @Test
  fun testTranslocoDirectiveMetadataStubBuilding(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("transloco/ngneat-transloco.d.ts", "package.json")
    testMetadataStubBuilding("transloco/ngneat-transloco.metadata.json")
  }

  @Test
  fun testJsonFileType(): Unit = timeoutRunBlocking {
    val file = myFixture.configureByFile("package.json")!!
    assert(file.getViewProvider() is SingleRootFileViewProvider)
    assert(file.getViewProvider() !is MetadataFileViewProvider)
    assert(file.getViewProvider().getAllFiles()[0] is JsonFileImpl)
  }

  @Test
  fun testExtendsObfuscatedName(): Unit = timeoutRunBlocking {
    configureWithMetadataFiles("ng-zorro-antd")
    myFixture.configureByFiles("inherited_properties.html", "nz-col.component.d.ts", "nz-form-control.component.d.ts")
    myFixture.enableInspections(HtmlUnknownAttributeInspection::class.java,
                                AngularUndefinedBindingInspection::class.java)
    myFixture.checkHighlighting(true, false, true)
  }

  @Test
  fun testInterModuleExtends(): Unit = timeoutRunBlocking {
    configureWithMetadataFiles("ng-zorro-antd", "ant-design-icons-angular")
    myFixture.configureByFiles("inter_module_props.html", "inter_module_props.ts", "extends-comp.ts", "nz-icon.directive.d.ts",
                               "icon.directive.d.ts")
    myFixture.enableInspections(HtmlUnknownAttributeInspection::class.java,
                                AngularUndefinedBindingInspection::class.java)
    myFixture.checkHighlighting(true, false, true)
  }

  @Test
  fun testMetadataWithExportAliases(): Unit = timeoutRunBlocking {
    myFixture.copyDirectoryToProject("node_modules/export-aliases", ".")
    myFixture.configureByFile("package.json")
    val vFile = myFixture.getTempDirFixture().getFile("export.test.metadata.json")
    val file = readAction { myFixture.getPsiManager().findFile(vFile!!) }
    assert(file is MetadataFileImpl)
    val result = readAction { DebugUtil.psiToString(file!!, true, false) }
    PlatformTestUtil
      .assertSameLinesWithFile(File(getTestDataPath(), "node_modules/export-aliases/export.test.metadata.json.txt").toString(), result)
  }

  @Test
  fun testMaterialMetadataResolution(): Unit = timeoutRunBlocking {
    //Test component matching and indirect node module indexing
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_MATERIAL_7_2_1, Angular2TestModule.ANGULAR_COMMON_4_0_0)
    myFixture.enableInspections(AngularAmbiguousComponentTagInspection::class.java,
                                AngularUndefinedTagInspection::class.java)
    myFixture.configureByFile("material/module.ts")
    myFixture.checkHighlighting()
    withContext(Dispatchers.EDT) { myFixture.moveToOffsetBySignature("mat-form<caret>-field") }
    readAction {
      assertEquals("form-field.d.ts",
                   myFixture.polySymbolAtCaret()!!.psiContext!!.getContainingFile().getName())
    }
  }

  @Test
  fun testMaterialMetadataStubGeneration(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_MATERIAL_7_2_1, Angular2TestModule.ANGULAR_COMMON_4_0_0)
    val materialDir = myFixture.getTempDirFixture().getFile("node_modules/@angular/material")
    val pathPrefix = materialDir!!.getPath()
    val material = readAction { myFixture.getPsiManager().findDirectory(materialDir) }
    // to load AST for changed files before it's prohibited by "fileTreeAccessFilter"
    CodeInsightTestFixtureImpl.ensureIndexesUpToDate(myFixture.project)
    runReadActionBlocking { material!!.acceptChildren(object : PsiElementVisitor() {
      override fun visitFile(psiFile: PsiFile) {
        if (psiFile.getName().endsWith(".metadata.json")) {
          val relativeFile = FileUtil.getRelativePath(pathPrefix, psiFile.getVirtualFile().getPath(), '/')
          assert(psiFile is MetadataFileImpl) { relativeFile!! }
          val result = DebugUtil.psiToString(psiFile, true, false)
          PlatformTestUtil.assertSameLinesWithFile(File(getTestDataPath(), "material-stubs/$relativeFile.txt").toString(), result)
        }
      }

      override fun visitDirectory(dir: PsiDirectory) {
        val relativeFile = FileUtil.getRelativePath(
          pathPrefix, dir.getVirtualFile().getPath(), '/')
        if ("typings" != relativeFile) {
          dir.acceptChildren(this)
        }
      }
    }) }
  }

  @Test
  fun testIonicMetadataResolution(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.IONIC_ANGULAR_4_1_1)
    myFixture.copyDirectoryToProject("ionic", ".")
    myFixture.enableInspections(AngularAmbiguousComponentTagInspection::class.java,
                                AngularUndefinedTagInspection::class.java,
                                AngularUndefinedBindingInspection::class.java,
                                HtmlUnknownTagInspection::class.java,
                                HtmlUnknownAttributeInspection::class.java)
    myFixture.configureFromTempProjectFile("tab1.page.html")
    myFixture.checkHighlighting()
    withContext(Dispatchers.EDT) { myFixture.moveToOffsetBySignature("ion-card-<caret>subtitle") }
    readAction {
      assertEquals("proxies.d.ts",
                   myFixture.polySymbolAtCaret()!!.psiContext!!.getContainingFile().getName())
    }
  }

  @Test
  fun testFunctionPropertyMetadata(): Unit = timeoutRunBlocking {
    myFixture.copyDirectoryToProject("function_property", ".")
    myFixture.enableInspections(Angular2TemplateInspectionsProvider())
    myFixture.configureFromTempProjectFile("template.html")
    myFixture.checkHighlighting()
    readAction {
      assertEquals("my-lib.component.d.ts",
                   myFixture.polySymbolAtCaret()!!.psiContext!!.getContainingFile().getName())
    }
  }

  @Test
  fun testMultipleNodeModulesResolution(): Unit = timeoutRunBlocking {
    myFixture.copyDirectoryToProject("multiple_node_modules", ".")
    val metadataFile = myFixture.getTempDirFixture().getFile("foo/node_modules/modules-test/test.metadata.json")!!
    val file = readAction {
      myFixture.getPsiManager().findFile(metadataFile)!!
    }
    val nodeModule = readAction { (file.getFirstChild() as Angular2MetadataNodeModule) }
    for (check in listOf(Pair("Test1", "foo1.metadata.json"),
                         Pair("Test2", "root1.metadata.json"),
                         Pair("Test3", "bar1.metadata.json"))) {
      val reference1 = readAction { nodeModule.findMember("Test1") as Angular2MetadataReference? }
      assert(readAction { reference1!!.resolve() } != null) { check }
      readAction { assertEquals("foo1.metadata.json", reference1!!.resolve()!!.getContainingFile().getName(), check.toString()) }
    }
    // Should resolve to lexically first file
    assertEquals("bar1.metadata.json",
                 readAction { (nodeModule.findMember("Test4") as Angular2MetadataReference?)!!.resolve()!!.getContainingFile().getName() })
  }

  @Test
  fun testRouterLink(): Unit = timeoutRunBlocking {
    configureWithMetadataFiles("routerLink")
    myFixture.configureByFiles("routerLink.html")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("[routerLink]", "routerLink2")
  }

  @Test
  fun testOneTimeBindingAttributeCompletion2JavaScriptPrimeButton(): Unit = timeoutRunBlocking {
    configureWithMetadataFiles("primeButton")
    myFixture.configureByFiles("primeButton.html")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("icon", "iconPos", "label")
  }

  @Test
  fun testTemplate20Metadata(): Unit = timeoutRunBlocking {
    configureWithMetadataFiles("template")
    myFixture.configureByFiles("template.html")
    val resolve = resolveToPolySymbolSourceContext("*myHover<caret>List")
    assertEquals("template.metadata.json", resolve.getContainingFile().getName())
    readAction { Angular2TestUtil.assertUnresolvedReference("myHover<caret>List", myFixture) }
  }

  @Test
  fun testNoTemplate20Metadata(): Unit = timeoutRunBlocking {
    configureWithMetadataFiles("noTemplate")
    myFixture.configureByFiles("noTemplate.html")
    val resolve = resolveToPolySymbolSourceContext("myHover<caret>List")
    assertEquals("noTemplate.metadata.json", resolve.getContainingFile().getName())
  }

  @Test
  fun testTemplate20NoMetadata(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("template.html", "package.json", "template.ts")
    val resolve = resolveToPolySymbolSourceContext("*myHover<caret>List")
    assertEquals("template.ts", resolve.getContainingFile().getName())
    readAction { Angular2TestUtil.assertUnresolvedReference("myHover<caret>List", myFixture) }
  }

  @Test
  fun testNoTemplate20NoMetadata(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("noTemplate.html", "package.json", "noTemplate.ts")
    val resolve = resolveToPolySymbolSourceContext("myHover<caret>List")
    assertEquals("noTemplate.ts", resolve.getContainingFile().getName())
  }

  @Test
  fun testSelectorListSpacesCompiled(): Unit = timeoutRunBlocking {
    configureWithMetadataFiles("flexOrder")
    myFixture.configureByFiles("flexOrder.html")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("[fxFlexOrder]")
  }

  @Test
  fun testNoStandardJSEventsUnknownTag(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("flexOrder.html", "package.json")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).doesNotContain("onclick", "onkeyup")
  }

  @Test
  fun testVirtualInOuts(): Unit = timeoutRunBlocking {
    configureWithMetadataFiles("ionic")
    myFixture.configureByFiles("div.html")
    myFixture.type("ion-item ")
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("fakeInput", "[fakeInput]", "(fakeOutput)")
  }

  @Test
  fun testTranslocoDirective(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(Angular2TemplateInspectionsProvider())
    myFixture.copyDirectoryToProject("transloco", ".")
    myFixture.configureByFile("package.json")
    myFixture.configureFromTempProjectFile("transloco.html")
    myFixture.checkHighlighting()
  }

  private fun testMetadataStubBuilding(metadataJson: String, psiOutput: String = metadataJson.removeSuffix(".json") + ".psi.txt") {
    val vFile = myFixture.copyFileToProject(metadataJson)
    val result = runReadActionBlocking {
      val file = myFixture.getPsiManager().findFile(vFile)
      assert(file is MetadataFileImpl)
      DebugUtil.psiToString(file!!, true, false)
    }
    PlatformTestUtil.assertSameLinesWithFile(File(getTestDataPath(), psiOutput).toString(), result)
  }

  private fun configureWithMetadataFiles(vararg names: String) {
    myFixture.configureByFiles("package.json")
    for (name in names) {
      myFixture.configureByFiles("$name.d.ts")
      myFixture.copyFileToProject("$name.metadata.json")
    }
  }
}
