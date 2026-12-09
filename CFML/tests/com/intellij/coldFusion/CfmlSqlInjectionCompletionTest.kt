package com.intellij.coldFusion

import com.intellij.codeInsight.completion.CompletionType
import com.intellij.database.testFramework.DatabaseTestUtils.setDialectMapping
import com.intellij.database.util.SqlDialects
import com.intellij.openapi.application.EDT
import com.intellij.openapi.project.Project
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.sql.dialects.SqlLanguageDialect
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.fixtures.CodeInsightTestFixture
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.util.FileContentUtil
import com.intellij.util.containers.ContainerUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInfo
import java.util.Arrays

/**
 * SQL injection completion tests for CFML without using data from datasource. Assuming that it is necessary to test only one of dialects, so let's take SQL92 for example.  Original tests and data are got from {@link com.intellij.sql.completion.AllSqlCompletionTest}
 *
 * @author Sergey Karashevich
 */
@TestApplication
@TestDataPath($$"$PROJECT_ROOT/contrib/CFML/testData/injection")
class CfmlSqlInjectionCompletionTest {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)
  private val project: Project get() = myFixture.project
  private lateinit var testName: String

  val CFML_QUERY_TEMPLATE = "<cfquery><insert></cfquery>"

  @BeforeEach
  fun setUp(testInfo: TestInfo) {
    testName = PlatformTestUtil.getTestName(testInfo.testMethod.get().name, true)
  }

  @Test
  fun testUpdate(): Unit =
    doTestVariants("create table ttt ( ); update <caret>", CompletionType.BASIC, 1, true, "ttt")

  @Test
  fun testInsert(): Unit =
    doTestVariants("create table ttt ( ); insert into <caret>", CompletionType.BASIC, 1, true, "ttt")

  @Test
  fun testSelect(): Unit =
    doTestVariants("create table ttt ( ccc int); select <caret>", CompletionType.BASIC, 1, true, "ccc")

  // IDEA-90682
  @Test
  fun testTableColumnListCompletion(): Unit =
    doTestVariants(
      "CREATE TABLE new_table (col INT, col2 INT, col3 INT DEFAULT 1, col4 INT DEFAULT 1, col5 INT); INSERT INTO new_table (<caret>)",
      CompletionType.BASIC, 0, true, "col, col2, col3, col4, col5", "col, col2, col5")


  @Test
  fun testSmartCompletionInsert2(): Unit =
    doTestVariants("CREATE TABLE new_table (col INT, col2 INT, col3 INT, col4 INT, col5 INT); INSERT INTO new_table (id, <caret>)",
                   CompletionType.BASIC, 0, false, "col, col2, col3, col4, col5")


  @Test
  fun testRecoveredSelectCompletion(): Unit =
    doTestVariants("CREATE TABLE a (aa int);CREATE TABLE b (bb int);SELECT c.<caret> c.aa from a c",
                   CompletionType.BASIC, 1, false, "bb")


  @Test
  fun testFastConsumeBreaksCompletion(): Unit =
    doTestVariants("SELECT (1 <caret>)", CompletionType.BASIC, 1, true, "IN")

  @Test
  fun testNoExtraCompletion(): Unit =
    doTestVariants("CREATE TABLE t1(foo int); SELECT tt.f<caret>aq FROM t1 tt;", CompletionType.BASIC, 1, false, "faq")

  fun doTestVariants(sql: String,
                              type: CompletionType,
                              count: Int,
                              contains: Boolean,
                              vararg variants: String) {
    val dialect = SqlDialects.findDialectById("SQL92")
    setDialectMapping(project, null, dialect as SqlLanguageDialect)
    val file = myFixture.file
    if (file != null) timeoutRunBlocking {
      withContext(Dispatchers.EDT) {
        FileContentUtil.reparseFiles(project, listOf<VirtualFile>(file.virtualFile), false)
      }
    }
    println(javaClass.simpleName + "." + testName + ": " + dialect.getID())
    configureByTemplate(CFML_QUERY_TEMPLATE, sql)
    myFixture.testVariantsInner(type, count, contains, variants)
  }

  private fun configureByTemplate(cfmlTemplate: String, sqlInjection: String) {
    val CFML_FILE_TEXT = cfmlTemplate.replace("<insert>", sqlInjection)
    myFixture.configureByText("a.cfml", CFML_FILE_TEXT)
  }

}

fun CodeInsightTestFixture.testVariantsInner(
  type: CompletionType,
  count: Int,
  contains: Boolean,
  variants: Array<out String>) {
  complete(type, count)
  val stringList = lookupElementStrings
  assertNotNull(stringList)
  if (contains) {
    val missing = ArrayList(Arrays.asList(*variants))
    missing.removeAll(stringList!!)
    assertTrue(
      missing.isEmpty(), "Missing variants: " + missing + "\nTop 10:\n" + ContainerUtil.getFirstItems(stringList, 10))
  }
  else {
    val missing = ArrayList(Arrays.asList(*variants))
    missing.retainAll(stringList!!)
    assertTrue(missing.isEmpty(), "Present variants: $missing")
  }
}
