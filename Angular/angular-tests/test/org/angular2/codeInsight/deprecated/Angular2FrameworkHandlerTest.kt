// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.deprecated

import com.intellij.lang.javascript.psi.ecma6.ES6Decorator
import com.intellij.lang.javascript.psi.ecma6.TypeScriptClass
import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.readAction
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.util.Disposer
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiManager
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.RegistryKey
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.util.containers.ContainerUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.angular2.Angular2TemplateInspectionsProvider
import org.angular2.Angular2TestUtil
import org.angular2.entities.Angular2Component
import org.angular2.entities.Angular2Declaration
import org.angular2.entities.Angular2FrameworkHandler
import org.angular2.entities.Angular2Module
import org.angular2.entities.source.Angular2SourceUtil
import org.angular2.entities.source.Angular2SourceUtil.findComponentClasses
import org.angular2.inspections.AngularMissingOrInvalidDeclarationInModuleInspection
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertIterableEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@Deprecated("Use test appropriate for IDE feature being tested - e.g. completion/resolve/highlighting ")
@TestApplication
@RegistryKey(key = "ast.loading.filter", value = "true")
class Angular2FrameworkHandlerTest {
  private val projectFixture = codeInsightProjectFixture()
  private val myFixture by codeInsightFixture(projectFixture)

  @BeforeEach
  fun setUp() {
    myFixture.testDataPath = getTestDataPath()
  }

  private fun getTestDataPath(): String {
    return Angular2TestUtil.getBaseTestDataPath() + "deprecated/frameworkHandler"
  }

  @Test
  fun testAdditionalComponentClasses(): Unit = timeoutRunBlocking {
    val disposable = Disposer.newDisposable()
    Disposer.register(myFixture.testRootDisposable, disposable)
    Angular2FrameworkHandler.EP_NAME.point.registerExtension(object : Angular2FrameworkHandler {
      override fun findAdditionalComponentClasses(context: PsiFile): List<TypeScriptClass> {
        val componentsFile = PsiManager.getInstance(myFixture.project).findFile(myFixture.findFileInTempDir("components.ts"))
        return Angular2SourceUtil.findComponentClassesInFile(
          componentsFile!!) { cls: TypeScriptClass, dec: ES6Decorator? -> "FooComponent" == cls.getName() }
      }
    }, disposable)
    myFixture.configureByFiles("components.ts", "package.json")
    myFixture.configureByText("test.html", "{{ <caret> }}")
    assertEquals(1, readAction { findComponentClasses(myFixture.getFile()).size })
    myFixture.completeBasic()
    assertIterableEquals(listOf("\$any", "fooField1", "fooField2"), ContainerUtil.sorted(
      Angular2TestUtil.renderLookupItems(myFixture, false, false, true)))
    Disposer.dispose(disposable)
    withContext(Dispatchers.EDT) { PsiManager.getInstance(myFixture.project).dropPsiCaches() }
    assertEquals(0, readAction { findComponentClasses(myFixture.getFile()).size })
    myFixture.completeBasic()
    assertIterableEquals(listOf("\$any"), ContainerUtil.sorted(
      Angular2TestUtil.renderLookupItems(myFixture, false, false, true)))
  }

  @Test
  fun testSelectModuleForDeclarationsScope(): Unit = timeoutRunBlocking {
    val disposable = Disposer.newDisposable()
    Disposer.register(myFixture.testRootDisposable, disposable)
    Angular2FrameworkHandler.EP_NAME.point.registerExtension(object : Angular2FrameworkHandler {
      override fun selectModuleForDeclarationsScope(
        modules: Collection<Angular2Module>,
        component: Angular2Component,
        context: PsiFile,
      ): Angular2Module {
        return modules.first { it.getName() == "FooModule" }
      }
    }, disposable)
    myFixture.enableInspections(Angular2TemplateInspectionsProvider())
    myFixture.configureByFiles("multi-module.ts", "package.json")
    myFixture.configureByText("template.html",
                              """
                                <app-foo></app-foo>
                                <<error descr="Component or directive matching app-bar element is out of scope of the current template">app-bar</error>></app-bar>
                                <<warning descr="Unknown html tag foobar">foobar</warning>></<warning descr="Unknown html tag foobar">foobar</warning>>
                                """.trimIndent())
    myFixture.checkHighlighting()
    Disposer.dispose(disposable)
    val template = readAction { myFixture.getFile().virtualFile }
    WriteCommandAction.runWriteCommandAction(myFixture.project) { template.delete(this) }
    myFixture.configureByText("template.html",
                              """
                                <<error descr="Component or directive matching app-foo element is out of scope of the current template">app-foo</error>></app-foo>
                                <app-bar></app-bar>
                                <<warning descr="Unknown html tag foobar">foobar</warning>></<warning descr="Unknown html tag foobar">foobar</warning>>
                                """.trimIndent())
    myFixture.checkHighlighting()
  }

  @Test
  fun testSuppressModuleInspectionErrors(): Unit = timeoutRunBlocking {
    Angular2FrameworkHandler.EP_NAME.point.registerExtension(object : Angular2FrameworkHandler {
      override fun suppressModuleInspectionErrors(
        modules: Collection<Angular2Module>,
        declaration: Angular2Declaration,
      ): Boolean {
        return "FooComponent" == declaration.getName()
      }
    }, myFixture.testRootDisposable)
    myFixture.enableInspections(AngularMissingOrInvalidDeclarationInModuleInspection())
    myFixture.configureByFiles("multi-module-errors.ts", "package.json")
    myFixture.checkHighlighting()
  }
}
