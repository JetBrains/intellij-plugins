// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.deprecated

import com.intellij.lang.css.CSSLanguage
import com.intellij.lang.html.HTMLLanguage
import com.intellij.lang.injection.InjectedLanguageManager
import com.intellij.lang.javascript.JavaScriptSupportLoader
import com.intellij.lang.javascript.TypeScriptTestUtil
import com.intellij.lang.javascript.inspections.JSUnusedGlobalSymbolsInspection
import com.intellij.lang.javascript.inspections.JSUnusedLocalSymbolsInspection
import com.intellij.lang.javascript.psi.JSElement
import com.intellij.lang.javascript.psi.JSVariable
import com.intellij.lang.javascript.psi.ecma6.TypeScriptFunction
import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.application.WriteAction
import com.intellij.openapi.application.readAction
import com.intellij.openapi.project.Project
import com.intellij.openapi.roots.ModifiableRootModel
import com.intellij.openapi.roots.ModuleRootModificationUtil
import com.intellij.openapi.roots.ProjectFileIndex
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.ModificationTracker
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.polySymbols.context.PolyContext
import com.intellij.polySymbols.context.PolyContextProvider
import com.intellij.polySymbols.context.impl.PolyContextProviderExtensionPoint
import com.intellij.polySymbols.framework.PolySymbolFramework.Companion.KIND_FRAMEWORK
import com.intellij.polySymbols.testFramework.moveToOffsetBySignature
import com.intellij.polySymbols.testFramework.resolveReference
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.util.CachedValueProvider
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.RegistryKey
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.util.containers.ContainerUtil
import com.intellij.util.ui.UIUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.angular2.Angular2TestModule
import org.angular2.Angular2TestModule.Companion.configureDependencies
import org.angular2.Angular2TestUtil
import org.angular2.lang.Angular2LangUtil.isAngular2Context
import org.angular2.lang.expr.Angular2Language
import org.angular2.lang.html.Angular2HtmlLanguage
import org.angular2.lang.html.psi.Angular2HtmlTemplateBindings
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@Deprecated("Use test appropriate for IDE feature being tested - e.g. completion/resolve/highlighting ")
@TestApplication
@RegistryKey(key = "ast.loading.filter", value = "true")
class Angular2InjectionsTest {
  private val projectFixture = codeInsightProjectFixture()
  private val myFixture by codeInsightFixture(projectFixture)

  @BeforeEach
  fun setUp() {
    myFixture.testDataPath = getTestDataPath()
  }

  private fun getTestDataPath(): String {
    return Angular2TestUtil.getBaseTestDataPath() + "deprecated/injections"
  }

  @Test
  fun testAngular2EmptyInterpolation(): Unit = timeoutRunBlocking {
    myFixture.testCompletion("emptyInterpolation.html", "emptyInterpolation.after.html",
                             "package.json", "emptyInterpolation.ts")
  }

  @Test
  fun testAngular2NonEmptyInterpolation(): Unit = timeoutRunBlocking {
    myFixture.testCompletion("nonEmptyInterpolation.html", "nonEmptyInterpolation.after.html",
                             "package.json", "nonEmptyInterpolation.ts")
  }

  @Test
  fun testEventHandler2Resolve(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("event.html", "package.json", "event.ts")
    readAction { checkVariableResolve("callAnonymous<caret>Api()", "callAnonymousApi", TypeScriptFunction::class.java) }
  }

  @Test
  fun testEventHandlerPrivate2Resolve(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("event_private.html", "package.json", "event_private.ts")
    readAction { checkVariableResolve("callAnonymous<caret>Api()", "callAnonymousApi", TypeScriptFunction::class.java) }
  }

  @Test
  fun testNgIfResolve(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("ngIf.ts", "ng_if.ts", "package.json")
    readAction { checkVariableResolve("my_use<caret>r.last", "my_user", JSVariable::class.java) }
  }

  private fun <T : JSElement?> checkVariableResolve(signature: String, varName: String, varClass: Class<T>) {
    Angular2TestUtil.checkVariableResolve(signature, varName, varClass, myFixture)
  }

  @Test
  fun testStyles2(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("custom.ts", "package.json")
    val language = readAction {
      val offset = Angular2TestUtil.findOffsetBySignature("Helvetica <caret>Neue", myFixture.getFile())
      val element = InjectedLanguageManager.getInstance(myFixture.project).findInjectedElementAt(myFixture.getFile(), offset)
      element!!.getLanguage()
    }
    assertEquals(CSSLanguage.INSTANCE, language)
  }

  @Test
  fun testNonArrayStyles(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("nonArrayStyles.ts", "package.json")
    val language = readAction {
      val offset = Angular2TestUtil.findOffsetBySignature("Helvetica <caret>Neue", myFixture.getFile())
      val element = InjectedLanguageManager.getInstance(myFixture.project).findInjectedElementAt(myFixture.getFile(), offset)
      element!!.getLanguage()
    }
    assertEquals(CSSLanguage.INSTANCE, language)
  }

  @Test
  fun testHost(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("host.ts", "package.json")
    for (signature in listOf(Pair("eve<caret>nt", Angular2Language),
                             Pair("bind<caret>ing", Angular2Language),
                             Pair("at<caret>tribute", JavaScriptSupportLoader.TYPESCRIPT))) {
      val language = readAction {
        val offset = Angular2TestUtil.findOffsetBySignature(signature.first, myFixture.getFile())
        var element = InjectedLanguageManager.getInstance(
          myFixture.project).findInjectedElementAt(myFixture.getFile(), offset)
        if (element == null) {
          element = myFixture.getFile().findElementAt(offset)
        }
        element!!.getContainingFile().getLanguage()
      }
      assertEquals(signature.second, language, signature.first)
    }
  }

  @Test
  fun testNonAngular(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("nonAngularComponent.ts", "package.json")
    for (signature in listOf(Pair("<foo><caret></foo>", HTMLLanguage.INSTANCE),
                             Pair("eve<caret>nt", JavaScriptSupportLoader.TYPESCRIPT),
                             Pair("bind<caret>ing", JavaScriptSupportLoader.TYPESCRIPT),
                             Pair("at<caret>tribute", JavaScriptSupportLoader.TYPESCRIPT))) {
      val language = readAction {
        val offset = Angular2TestUtil.findOffsetBySignature(signature.first, myFixture.getFile())
        var element = InjectedLanguageManager.getInstance(
          myFixture.project).findInjectedElementAt(myFixture.getFile(), offset)
        if (element == null) {
          element = myFixture.getFile().findElementAt(offset)
        }
        element!!.getContainingFile().getLanguage()
      }
      assertEquals(signature.second, language, signature.first)
    }
  }

  @Test
  fun testNgForExternalCompletion(): Unit = timeoutRunBlocking {
    myFixture.testCompletion("ngFor.html", "ngFor.after.html", "package.json")
  }

  @Test
  fun testNgForExternalResolve(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("ngFor.after.html", "ngFor.ts", "ng_for_of.ts", "package.json")
    readAction { checkVariableResolve("\"myTo<caret>do\"", "myTodo", JSVariable::class.java) }
  }

  @Test
  fun testNgForInlineCompletion(): Unit = timeoutRunBlocking {
    myFixture.testCompletion("ngFor.ts", "ngFor.after.ts", "package.json")
  }

  @Test
  fun testNgForInlineResolve(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("ngFor.after.ts", "ng_for_of.ts", "package.json")
    readAction { checkVariableResolve("\"myTo<caret>do\"", "myTodo", JSVariable::class.java) }
  }

  @Test
  fun `test$EventExternalCompletion`(): Unit = timeoutRunBlocking {
    myFixture.testCompletion("\$event.html", "\$event.after.html", "package.json")
  }

  @Test
  fun `test$EventInlineCompletion`(): Unit = timeoutRunBlocking {
    myFixture.testCompletion("\$event.ts", "\$event.after.ts", "package.json")
  }

  @Test
  fun testUserSpecifiedInjection(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_CORE_16_2_8)
    myFixture.configureByFiles("userSpecifiedLang.ts")
    for (signature in listOf(Pair("<div><caret></div>", Angular2HtmlLanguage.id),
                             Pair("\$text<caret>-color", "SCSS"),  //fails if correct order of injectors is not ensured
                             Pair("color: <caret>#00aa00", CSSLanguage.INSTANCE.id))) {
      val languageId = readAction {
        val offset = Angular2TestUtil.findOffsetBySignature(signature.first, myFixture.getFile())
        val element = InjectedLanguageManager.getInstance(
          myFixture.project).findInjectedElementAt(myFixture.getFile(), offset)
        element!!.getContainingFile().getLanguage().id
      }
      assertEquals(signature.second, languageId, signature.first)
    }
  }

  @Test
  fun testNoInjectionInHTMLTemplateLiteral(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("noInjection.html", "package.json")
    readAction {
      val offset = Angular2TestUtil.findOffsetBySignature("b<caret>ar", myFixture.getFile())
      assert(offset > 0)
      val injection = InjectedLanguageManager.getInstance(myFixture.project).findInjectedElementAt(myFixture.getFile(), offset)
      assertNull(injection, "There should be no injection")
    }
  }

  @Test
  fun testPrivateMembersOrder(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("event_private.html", "event_private.ts", "package.json")
    myFixture.completeBasic()
    assertEquals(listOf("_callApi", "callSecuredApi", "callZ", "callA", "callAnonymousApi"),
                 Angular2TestUtil.renderLookupItems(myFixture, false, false, true),
                 "Private members should be sorted after public ones")
  }

  @Test
  fun testResolutionWithDifferentTemplateName(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("event_different_name2.html", "package.json", "event_different_name.ts")
    readAction { checkVariableResolve("callAnonymous<caret>Api()", "callAnonymousApi", TypeScriptFunction::class.java) }
  }

  @Test
  fun testIntermediateFoldersWithPackageJson1(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("inner/event.html", "package.json", "inner/package.json", "inner/event.ts")
    readAction { checkVariableResolve("callAnonymous<caret>Api()", "callAnonymousApi", TypeScriptFunction::class.java) }
  }

  @Test
  fun testIntermediateFoldersWithPackageJson2(): Unit = timeoutRunBlocking {
    val files = myFixture.configureByFiles("inner/event.html", "inner/package.json", "inner/event.ts",
                                           "inner2/event.html", "inner2/package.json", "inner2/event.ts")
    readAction {
      val offsetBySignature = Angular2TestUtil.findOffsetBySignature("callAnonymous<caret>Api()", myFixture.getFile())
      assertNull(myFixture.getFile().findReferenceAt(offsetBySignature))
    }
    withContext(Dispatchers.EDT) { myFixture.openFileInEditor(files[3].getViewProvider().getVirtualFile()) }
    readAction { checkVariableResolve("callAnonymous<caret>Api()", "callAnonymousApi", TypeScriptFunction::class.java) }
  }

  @Test
  fun testNodeModulesBasedInclusionCheck1(): Unit = timeoutRunBlocking {
    myFixture.copyDirectoryToProject("node-modules-check", ".")
    myFixture.configureFromTempProjectFile("inner/event.html")
    readAction { checkVariableResolve("callAnonymous<caret>Api()", "callAnonymousApi", TypeScriptFunction::class.java) }
    myFixture.configureFromTempProjectFile("inner2/event.html")
    readAction { checkVariableResolve("callAnonymous<caret>Api()", "callAnonymousApi", TypeScriptFunction::class.java) }
  }

  @Test
  fun testAngularCliLibrary(): Unit = timeoutRunBlocking {
    myFixture.copyDirectoryToProject("angular-cli-lib", ".")
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_L10N_4_2_0)

    // Add "dist" folder to excludes
    val module = myFixture.module
    ModuleRootModificationUtil.updateModel(module) { model: ModifiableRootModel ->
      val folder = model.getContentEntries()[0].addExcludeFolder(
        myFixture.getTempDirFixture().getFile("dist")!!)
      Disposer.register(myFixture.testRootDisposable) {
        ModuleRootModificationUtil.updateModel(
          module) { model2: ModifiableRootModel -> model2.getContentEntries()[0].removeExcludeFolder(folder) }
      }
    }

    // This should trigger immediate library update
    withContext(Dispatchers.EDT) { TypeScriptTestUtil.waitForLibraryUpdate(myFixture) }

    // Ensure we are set up correctly
    val check = myFixture.getTempDirFixture().getFile("dist/check")!!
    val packageJson = myFixture.getTempDirFixture().getFile("dist/my-common-ui-lib/package.json")!!
    ReadAction.run<RuntimeException> {
      assertTrue(ProjectFileIndex.getInstance(myFixture.project).isExcluded(check))
      assertTrue(ProjectFileIndex.getInstance(myFixture.project).isInLibrary(packageJson))
    }
    myFixture.configureFromTempProjectFile("src/app/home.component.html")
    val transform = readAction { myFixture.resolveReference("| trans<caret>late") }
    assertEquals("translate.pipe.d.ts", readAction { transform.getContainingFile().getName() })
    assertInstanceOf(TypeScriptFunction::class.java, transform)
  }

  @Test
  fun testCustomContextProvider(): Unit = timeoutRunBlocking {
    val disposable = Disposer.newDisposable()
    PolyContext.POLY_SYMBOLS_CONTEXT_EP
      .point!!
      .registerExtension(
        PolyContextProviderExtensionPoint(KIND_FRAMEWORK, object : PolyContextProvider {
          override fun getContextNames(project: Project, directory: VirtualFile): CachedValueProvider.Result<Map<String, Int>> {
            return CachedValueProvider.Result.create(mapOf("angular" to 1), ModificationTracker.EVER_CHANGED)
          }
        }),
        disposable)
    myFixture.configureByFiles("inner/event.html", "inner/package.json", "inner/event.ts")
    readAction { checkVariableResolve("callAnonymous<caret>Api()", "callAnonymousApi", TypeScriptFunction::class.java) }
    Disposer.dispose(disposable)

    // Force reload of roots
    readAction { isAngular2Context(myFixture.getFile()) }
    withContext(Dispatchers.EDT) { UIUtil.dispatchAllInvocationEvents() }
    readAction {
      val offsetBySignature = Angular2TestUtil.findOffsetBySignature("callAnonymous<caret>Api()", myFixture.getFile())
      assertNull(myFixture.getFile().findReferenceAt(offsetBySignature))
    }
  }

  @Test
  fun testAngularCliProjectWithReact(): Unit = timeoutRunBlocking {
    myFixture.configureByText("package.json", """{ "dependencies": {"react": "*"} }""")
    myFixture.configureByText("angular.json", """{"projects":{"test":{"sourceRoot":"src","root":""}}}""")
    assertEquals(HTMLLanguage.INSTANCE, myFixture.configureByText("root.html", "").language)
    myFixture.tempDirFixture.createFile("src/src.html")
    assertEquals(Angular2HtmlLanguage, myFixture.configureFromTempProjectFile("src/src.html").language)
  }

  @Test
  fun testTemplateReferencedThroughImportStatement(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("event_private.html", "package.json", "event_private.import.ts")
    readAction { checkVariableResolve("callAnonymous<caret>Api()", "callAnonymousApi", TypeScriptFunction::class.java) }
  }

  @Test
  fun testUnclosedTemplateAttribute(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("unclosedTemplate.html", "package.json")
    readAction { assertInstanceOf(Angular2HtmlTemplateBindings::class.java, myFixture.getFile().findElementAt(myFixture.getCaretOffset())!!.getParent()) }
  }

  @Test
  fun testMultiPartTemplateString(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(JSUnusedGlobalSymbolsInspection::class.java,
                                JSUnusedLocalSymbolsInspection::class.java)
    myFixture.configureByFiles("multipart-template-string.ts", "package.json")
    myFixture.checkHighlighting(true, false, true)
  }

  @Test
  fun testCompletionOnTemplateReferenceVariable(): Unit = timeoutRunBlocking {
    myFixture.configureDependencies(Angular2TestModule.ANGULAR_CORE_4_0_0)
    myFixture.configureByFiles("ref-var.html", "ref-var.ts")
    val defaultProps: List<String> = mutableListOf("constructor", "hasOwnProperty", "isPrototypeOf", "propertyIsEnumerable",
                                                   "toLocaleString", "toString", "valueOf")
    for (check in listOf(
      Pair("comp", ContainerUtil.prepend(defaultProps, "myCompProp")),
      Pair("dir", ContainerUtil.prepend(defaultProps, "myDirectiveProp")),
      Pair("template", ContainerUtil.prepend(defaultProps, "createEmbeddedView", "elementRef"))
    )) {
      withContext(Dispatchers.EDT) {
        myFixture.moveToOffsetBySignature(check.first + "Ref.<caret>")
        myFixture.completeBasic()
      }
      assertEquals(ContainerUtil.sorted(check.second),
                   ContainerUtil.sorted(myFixture.getLookupElementStrings()!!),
                   "Issue with " + check.first)
    }
  }

  @Test
  fun testInterpolationTyping(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("interpolation.html", "package.json")
    myFixture.type("{{foo")
    val doc = myFixture.getDocument(myFixture.getFile())
    assertEquals("<div>{{foo}}</div>", doc.text)
    WriteAction.runAndWait<RuntimeException> {
      PsiDocumentManager.getInstance(
        myFixture.project).commitDocument(doc)
    }
    myFixture.type("}}bar")
    assertEquals("<div>{{foo}}bar</div>", doc.text)
  }

  @Test
  fun testTopLevelThisCompletion(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("top-level-this.ts", "package.json")
    myFixture.completeBasic()
    assertThat(ContainerUtil.sorted(myFixture.getLookupElementStrings()!!)).hasSameElementsAs(ContainerUtil.sorted(
      mutableListOf("getSomething", "\$any", "ref1", "title")))
  }
}
