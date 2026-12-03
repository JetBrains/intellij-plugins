// Copyright 2000-2019 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.angular2.css

import com.intellij.codeInspection.InspectionProfileEntry
import com.intellij.openapi.application.EDT
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.psi.css.inspections.CssUnknownPropertyInspection
import com.intellij.psi.css.inspections.CssUnusedSymbolInspection
import com.intellij.psi.css.inspections.invalid.CssUnknownTargetInspection
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.angular2.Angular2TestUtil
import org.jetbrains.plugins.scss.inspections.SassScssUnresolvedMixinInspection
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInfo

@TestApplication
class Angular2CssInspectionsTest {
  private val projectFixture = codeInsightProjectFixture()
  private val myFixture by codeInsightFixture(projectFixture)
  private lateinit var testMethodName: String

  @BeforeEach
  fun setUp(testInfo: TestInfo) {
    testMethodName = testInfo.testMethod.get().name
    myFixture.testDataPath = getTestDataPath()
  }

  private fun getTestDataPath(): String {
    return Angular2TestUtil.getBaseTestDataPath() + "css/inspections"
  }

  @Test
  fun testLocalStylesheet(): Unit = timeoutRunBlocking {
    doTest(CssUnusedSymbolInspection()) {
      myFixture.configureByFiles("local-stylesheet.ts", "package.json")
      myFixture.checkHighlighting()
    }
  }

  @Test
  fun testLocalStylesheetExtUsage(): Unit = timeoutRunBlocking {
    doTest(CssUnusedSymbolInspection()) {
      myFixture.configureByFiles("local-stylesheet-ext.ts", "local-stylesheet-ext.html", "local-stylesheet-ext.css", "package.json")
      myFixture.checkHighlighting()
    }
  }

  @Test
  fun testUnknownProperty(): Unit = timeoutRunBlocking {
    doTest(CssUnknownPropertyInspection()) {
      myFixture.configureByFiles("unknownCssProperty.html", "package.json")
      myFixture.checkHighlighting()
    }
  }

  @Test
  fun testPreprocessorIncludePaths(): Unit = timeoutRunBlocking {
    doTest(CssUnknownTargetInspection()) {
      myFixture.addFileToProject(".angular-cli.json",
                                 """
                                   {"projects": {"foo": { "root": "foo"}, "sassy3": { "root": "",
                                         "architect": {"build": {"builder": "z", "options": {"outputPath": "dist/sassy3",
                                               "stylePreprocessorOptions": {"includePaths": ["src/assets/styles"]}}}}}}}
                                   
                                   """.trimIndent())
      myFixture.addFileToProject("src/assets/styles/moofoo.sass", "")
      myFixture.configureByText("main.scss", """
        @import "moofoo";
        @import "moofoo.sass";
        @import '<error>incorrect</error>';
        
        """.trimIndent())
      myFixture.checkHighlighting()
    }
  }

  @Test
  fun testRelativeToAngularCliFolder(): Unit = timeoutRunBlocking {
    doTest(CssUnknownTargetInspection()) {
      myFixture.addFileToProject("package.json", "")
      myFixture.addFileToProject(".angular-cli.json", "{\"projects\": {\"foo\": { \"root\": \"foo\"}}}\n")
      myFixture.addFileToProject("foo/bar/_inFooBar.scss", "")
      val file = myFixture.addFileToProject("foo/src/main.scss", """
        @import 'foo/bar/inFooBar';
        @import 'foo/bar/inFooBar.scss';
        @import 'foo/bar/_inFooBar';
        @import 'foo/bar/_inFooBar.scss';
        @import 'bar/_inFooBar.scss'; // TODO not an error if Angular framework detected
        @import '<error>_inFooBar.scss</error>';
        
        """.trimIndent())
      withContext(Dispatchers.EDT) { myFixture.openFileInEditor(file.getVirtualFile()) }
      myFixture.checkHighlighting()
    }
  }

  @Test
  fun testBaseURLPriority(): Unit = timeoutRunBlocking {
    doTest(CssUnknownTargetInspection()) {
      myFixture.addFileToProject("package.json", "")
      myFixture.addFileToProject("tsconfig.json", "{\"compilerOptions\": {\"baseUrl\": \"./\"}}")
      myFixture.addFileToProject(".angular-cli.json",
                                 """
                                   {"projects": {"foo": { "root": "foo",
                                         "architect": {"build": {"builder": "z", "options": {"outputPath": "dist/sassy3",
                                               "tsConfig":"tsconfig.json","stylePreprocessorOptions": {"includePaths": ["foo/bar"]}}}}}}}
                                   
                                   """.trimIndent())
      myFixture.addFileToProject("baz/inBaz.scss", "")
      myFixture.addFileToProject("foo/bar/_inFooBar.scss", "")
      myFixture.addFileToProject("foo/foo/bar/_inFooFooBar.scss", "")
      val file = myFixture.addFileToProject("foo/src/main.scss", """
        @import 'inFooBar';
        @import '_inFooBar.scss';
        @import '<error>~bar</error>/<error>_inFooBar.scss</error>';
        @import '~baz/inBaz.scss';
        @import 'baz/inBaz';
        @import '<error>inBaz.scss</error>';
        @import '<error>inFooFooBar</error>';
        
        """.trimIndent())
      withContext(Dispatchers.EDT) { myFixture.openFileInEditor(file.getVirtualFile()) }
      myFixture.checkHighlighting()
    }
  }

  @Test
  fun testIncludedPathsRelativeToCliFolder(): Unit = timeoutRunBlocking {
    doTest(CssUnknownTargetInspection()) {
      myFixture.addFileToProject("package.json", "")
      myFixture.addFileToProject(".angular-cli.json",
                                 """
                                   {"projects": {"foo": { "root": "foo",
                                         "architect": {"build": {"builder": "z", "options": {"outputPath": "dist/sassy3",
                                               "stylePreprocessorOptions": {"includePaths": ["foo/bar"]}}}}}}}
                                   
                                   """.trimIndent())
      myFixture.addFileToProject("baz/inBaz.scss", "")
      myFixture.addFileToProject("foo/bar/_inFooBar.scss", "")
      myFixture.addFileToProject("foo/foo/bar/_inFooFooBar.scss", "")
      val file = myFixture.addFileToProject("foo/src/main.scss", """
        @import 'inFooBar';
        @import 'inFooBar.scss';
        @import '_inFooBar';
        @import '_inFooBar.scss';
        @import '~bar/_inFooBar.scss';
        @import '<error>~baz</error>/<error>inBaz.scss</error>';
        @import 'baz/inBaz';
        @import 'baz/inBaz.scss';
        @import '<error>inBaz.scss</error>';
        @import '<error>inFooFooBar</error>';
        @import '<error>inFooFooBar.scss</error>';
        @import '<error>_inFooFooBar</error>';
        @import '<error>_inFooFooBar.scss</error>';
        
        """.trimIndent())
      withContext(Dispatchers.EDT) { myFixture.openFileInEditor(file.getVirtualFile()) }
      myFixture.checkHighlighting()
    }
  }

  @Test
  fun testLegacyPreprocessorIncludePaths(): Unit = timeoutRunBlocking {
    doTest(CssUnknownTargetInspection()) {
      myFixture.addFileToProject(".angular-cli.json",
                                 """
                                   { "project": {"name": "scss-imports"},
                                             "apps": [
                                                { "root": "", "appRoot": "src", "assets": ["assets"]},
                                                { "stylePreprocessorOptions": {"includePaths": ["baz/qux"]}, "root": "foo/bar"}
                                   ]}
                                   """.trimIndent())
      myFixture.addFileToProject("src/sass/_var1.scss", "")
      myFixture.addFileToProject("foo/bar/baz/qux/_var2.scss", "")
      myFixture.addFileToProject("foo/bar/baz/qux/quux/_var3.scss", "")
      myFixture.configureByText("main.scss", """
        @import '<error>~sass</error>/<error>var1</error>';
        @import '<error>sass</error>/<error>var1</error>';
        @import '<error>~var1</error>';
        @import '~baz/qux/var2';
        @import '<error>~qux</error>/<error>var2</error>';
        @import 'quux/var3';
        @import '<error>~quux</error>/<error>var3</error>';
        
        """.trimIndent())
      myFixture.checkHighlighting()
    }
  }

  @Test
  fun testRelativePathWithAngularRoot(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(SassScssUnresolvedMixinInspection(), CssUnknownTargetInspection())
    //css doesn't have stubs
    myFixture.copyDirectoryToProject(PlatformTestUtil.getTestName(testMethodName, false), "")
    myFixture.configureFromTempProjectFile("dir/usage.scss")
    myFixture.checkHighlighting()
  }

  private suspend fun doTest(inspection: InspectionProfileEntry, testRunnable: suspend () -> Unit) {
    doTest(arrayOf(inspection), testRunnable)
  }

  private suspend fun doTest(inspections: Array<InspectionProfileEntry>, testRunnable: suspend () -> Unit) {
    myFixture.enableInspections(*inspections)
    var failure: Throwable? = null
    try {
      testRunnable()
    }
    catch (t: Throwable) {
      failure = t
      throw t
    }
    finally {
      try {
        myFixture.disableInspections(*inspections)
      }
      catch (e: Exception) {
        // UsefulTestCase.addSuppressedException failed the test after the test body.
        failure?.addSuppressed(e) ?: throw e
      }
    }
  }
}
