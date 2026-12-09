// Copyright 2000-2019 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package com.intellij.coldFusion

import com.intellij.codeInsight.daemon.impl.DaemonCodeAnalyzerImpl
import com.intellij.database.Dbms
import com.intellij.database.psi.DbDataSource
import com.intellij.database.psi.DbPsiFacade
import com.intellij.database.psi.DbPsiFacadeImpl
import com.intellij.database.testFramework.DatabaseTestUtils
import com.intellij.database.testFramework.DatabaseTestUtils.setDialectMapping
import com.intellij.database.util.SqlDialects
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.readAction
import com.intellij.openapi.application.runWriteAction
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.impl.PsiDocumentManagerBase
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.psi.impl.source.tree.LeafPsiElement
import com.intellij.sql.database.SqlDataSourceAutoSyncManager
import com.intellij.sql.database.SqlDataSourceImpl
import com.intellij.sql.database.SqlDataSourceManager
import com.intellij.sql.dialects.setDialectMappingSync
import com.intellij.sql.psi.SqlCommonKeywords
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.fixtures.CodeInsightTestFixture
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.util.FileContentUtil
import com.intellij.util.ui.UIUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInfo
import kotlin.time.Duration.Companion.minutes

/**
 * @author Sergey Karashevich
 */
@TestApplication
@TestDataPath($$"$PROJECT_ROOT/contrib/CFML/testData/injection")
class CfmlSqlInjectionTest {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)
  private val project: Project get() = myFixture.project
  private lateinit var testName: String

  @BeforeEach
  fun setUp(testInfo: TestInfo): Unit = timeoutRunBlocking(1.minutes) {
    testName = PlatformTestUtil.getTestName(testInfo.testMethod.get().name, true)
    withContext(Dispatchers.EDT) {
      myFixture.createDataSource("Sqlite.create.ddl")
      myFixture.createDataSource("Sqlite2.create.ddl")
    }
  }

  @Test
  fun testPlainSqlInjection() {
    prepare()
    val ref = getElementAtCaret()
    assertNotNull(ref)
    assertTrue(ref is LeafPsiElement)
    assertTrue((ref as LeafPsiElement).elementType == SqlCommonKeywords.SQL_SELECT)
  }

  @Test
  fun testWithCfqueryparam() {
    prepare()
    val ref = getElementAtCaret()
    assertNotNull(ref)
    assertTrue(ref is LeafPsiElement)
    assertTrue((ref as LeafPsiElement).elementType == SqlCommonKeywords.SQL_ORDER)
  }

  @Test
  fun testWithCfif() {
    prepare()
    val ref = getElementAtCaret()
    assertNotNull(ref)
    assertTrue(ref is LeafPsiElement)
    assertTrue((ref as LeafPsiElement).elementType == SqlCommonKeywords.SQL_JOIN)
  }

  @Test
  fun testWithExpression() {
    prepareWithDatabase()
    doHighlightText()
  }

  @Test
  fun testWithCfElse() {
    prepareWithDatabase()
    doHighlightText()
  }

  @Test
  fun testWithCfElse2() {
    prepareWithDatabase()
    doHighlightText(expectedErrorCount = 2)
  }

  @Test
  fun testWithFunctionalExpression() {
    prepareWithDatabase()
    doHighlightText()
  }

  private fun doHighlightText(expectedErrorCount: Int = 0) {
    myFixture.doHighlighting()
    var document = PsiDocumentManagerBase.getTopLevelDocument(myFixture.editor.document)
    val highlights = timeoutRunBlocking { readAction { DaemonCodeAnalyzerImpl.getHighlights(document, HighlightSeverity.ERROR, project) } }
    val errors = highlights.filter { it.severity == HighlightSeverity.ERROR }
    if (expectedErrorCount == 0) assertTrue(errors.isEmpty(), "Highlighting errors should be empty, but this file has: $errors")
    else assertEquals(expectedErrorCount, errors.size,
                               "Highlight errors count should be ${expectedErrorCount}, got ${errors.size}")
  }

  private fun getElementAtCaret(): PsiElement {
    val element = timeoutRunBlocking { readAction { myFixture.file.findElementAt(myFixture.caretOffset) } }
    assertNotNull(element)
    return element!!
  }

  private fun prepare() {
    myFixture.configureByFile("${testName}.test.cfml")
  }

  private fun prepareWithDatabase() {
    prepare()
    val dialect = SqlDialects.findDialectById("SQL92")!!
    setDialectMapping(project, myFixture.file.virtualFile, dialect)
    val file: PsiFile = myFixture.file
    timeoutRunBlocking {
      withContext(Dispatchers.EDT) {
        FileContentUtil.reparseFiles(project, listOf<VirtualFile>(file.virtualFile), false)
      }
    }
    myFixture.configureFromExistingVirtualFile(file.virtualFile)
  }

}

fun CodeInsightTestFixture.createDataSource(vararg ddlFiles: String): DbDataSource {
  val dialect = SqlDialects.getSqlDialect(Dbms.SQLITE)
  val urls = mutableListOf<String>()
  val project = project
  for (file in ddlFiles) {
    val virtualFile = copyFileToProject(file)
    runWriteAction {
      project.setDialectMappingSync(virtualFile, dialect)
    }
    urls.add(virtualFile.url)
  }

  UIUtil.dispatchAllInvocationEvents()
  IndexingTestUtil.waitUntilIndexesAreReady(project) // wait after setMapping
  val dataSource = SqlDataSourceImpl(dialect.dbms.name, project, null)
  dataSource.isAutoSync = false
  dataSource.urls = urls

  val dbPsiFacade = DbPsiFacade.getInstance(project) as DbPsiFacadeImpl
  val manager = SqlDataSourceManager.getInstance(project)
  assertNotNull(manager)

  val dataSourceElement = dbPsiFacade.createDataSourceWrapperElement(dataSource, manager)
  manager.addDataSource(dataSource)
  Disposer.register(testRootDisposable, Disposable {
    manager.removeDataSource(dataSource)
    UIUtil.dispatchAllInvocationEvents()
    dbPsiFacade.flushUpdates()
    UIUtil.dispatchAllInvocationEvents()
  })

  DatabaseTestUtils.invokeOnPooledThreadSync {
    timeoutRunBlocking {
      project.service<SqlDataSourceAutoSyncManager>().awaitComputed(dataSource)
    }
  }
  UIUtil.dispatchAllInvocationEvents()
  dbPsiFacade.flushUpdates()
  UIUtil.dispatchAllInvocationEvents()

  val files = dataSource.roots
  assertFalse(files.isEmpty())
  return dataSourceElement
}
