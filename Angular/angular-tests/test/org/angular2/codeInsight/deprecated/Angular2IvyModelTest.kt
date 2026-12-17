// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.deprecated

import com.intellij.codeInspection.htmlInspections.HtmlUnknownAttributeInspection
import com.intellij.codeInspection.htmlInspections.HtmlUnknownTagInspection
import com.intellij.lang.javascript.TypeScriptTestUtil
import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.readAction
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.polySymbols.testFramework.moveToOffsetBySignature
import com.intellij.polySymbols.testFramework.polySymbolAtCaret
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.RegistryKey
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.util.containers.ContainerUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.angular2.Angular2TemplateInspectionsProvider
import org.angular2.Angular2TestModule
import org.angular2.Angular2TestModule.Companion.configureDependencies
import org.angular2.Angular2TestUtil
import org.angular2.inspections.AngularAmbiguousComponentTagInspection
import org.angular2.inspections.AngularUndefinedBindingInspection
import org.angular2.inspections.AngularUndefinedTagInspection
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.seconds

@Deprecated("Use test appropriate for IDE feature being tested - e.g. completion/resolve/highlighting ")
@TestApplication
@RegistryKey(key = "ast.loading.filter", value = "true")
class Angular2IvyModelTest {
  companion object {
  }

  private val projectFixture = codeInsightProjectFixture()

  private val myFixture by codeInsightFixture(projectFixture)

  @BeforeEach
  fun setUp() {
    myFixture.testDataPath = getTestDataPath()
  }

  private fun getTestDataPath(): String {
    return Angular2TestUtil.getBaseTestDataPath() + "deprecated/metadata-ivy"
  }

  @Test
  fun testInterModuleExtends(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.NG_ZORRO_ANTD_8_5_0_IVY)
    myFixture.copyDirectoryToProject("ng-zorro", ".")
    myFixture.enableInspections(HtmlUnknownAttributeInspection::class.java,
                                AngularUndefinedBindingInspection::class.java)
    myFixture.configureFromTempProjectFile("inter_module_props.html")
    myFixture.checkHighlighting(true, false, true)
  }

  @Test
  fun testMixedMetadataResolution(): Unit = timeoutRunBlocking {
    TypeScriptTestUtil.forceDefaultTsConfig(myFixture.project, myFixture.testRootDisposable)
    //Test component matching, abstract class in hierarchy and indirect node module indexing
    myFixture.copyDirectoryToProject("material", ".")
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_CORE_9_1_1_MIXED, Angular2TestModule.ANGULAR_MATERIAL_8_2_3_MIXED)
    myFixture.enableInspections(Angular2TemplateInspectionsProvider())
    myFixture.configureFromTempProjectFile("module.ts")
    myFixture.checkHighlighting()
    withContext(Dispatchers.EDT) { myFixture.moveToOffsetBySignature("mat-form<caret>-field") }
    readAction {
      assertEquals("form-field.d.ts",
                   myFixture.polySymbolAtCaret()!!.psiContext!!.getContainingFile().getName())
    }
    withContext(Dispatchers.EDT) { myFixture.moveToOffsetBySignature("mat-tab<caret>-group") }
    readAction {
      assertEquals("tab-group.d.ts",
                   myFixture.polySymbolAtCaret()!!.psiContext!!.getContainingFile().getName())
    }
  }

  @Test
  fun testIonicMetadataResolution(): Unit = timeoutRunBlocking(20.seconds) {
    myFixture.copyDirectoryToProject("@ionic", ".")
    myFixture.configureDependencies(Angular2TestModule.IONIC_ANGULAR_4_11_4_IVY)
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
  fun testPriority(): Unit = timeoutRunBlocking {
    myFixture.copyDirectoryToProject("priority", ".")
    myFixture.configureFromTempProjectFile("template.html")
    myFixture.completeBasic()
    assertEquals(listOf("comp-ivy-bar", "comp-ivy-foo", "comp-meta-bar"),
                 ContainerUtil.sorted(myFixture.getLookupElementStrings()!!))
  }

  @Test
  fun testTransloco(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(Angular2TemplateInspectionsProvider())
    myFixture.copyDirectoryToProject("transloco", ".")
    myFixture.configureDependencies(Angular2TestModule.NGNEAT_TRANSLOCO_2_6_0_IVY)
    myFixture.configureFromTempProjectFile("transloco.html")
    myFixture.checkHighlighting()
  }

  @Test
  fun testPureIvyConstructorAttribute(): Unit = timeoutRunBlocking {
    myFixture.copyDirectoryToProject("pure-attr-support", ".")
    myFixture.enableInspections(Angular2TemplateInspectionsProvider())
    myFixture.configureFromTempProjectFile("template.html")
    myFixture.checkHighlighting()
  }

  @Test
  fun testStandaloneDeclarables(): Unit = timeoutRunBlocking {
    myFixture.copyDirectoryToProject("standalone-declarables", ".")
    myFixture.enableInspections(Angular2TemplateInspectionsProvider())
    myFixture.configureFromTempProjectFile("app.component.ts")
    myFixture.checkHighlighting()
  }
}
