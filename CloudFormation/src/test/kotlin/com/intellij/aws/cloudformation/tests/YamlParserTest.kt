package com.intellij.aws.cloudformation.tests

import com.intellij.aws.cloudformation.CloudFormationParser
import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.File

@TestApplication
class YamlParserTest {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)

  @BeforeEach
  fun setUp() {
    myFixture.testDataPath = TestUtil.getTestDataPath("parser/yaml")
  }

  @Test
  fun testFunShortForm() = runTest("funShortForm")
  @Test
  fun testQuotedTextValue() = runTest("quotedTextValue")
  @Test
  fun testCompactSequences() = runTest("compactSequences")
  @Test
  fun testMappings() = runTest("mappings")
  @Test
  fun testParameters() = runTest("parameters")
  @Test
  fun testNestedFunctions() = runTest("nestedFunctions")
  @Test
  fun testNestedFunctions2() = runTest("nestedFunctions2")

  fun runTest(name: String) {
    val file = myFixture.configureByFile("$name.yaml")
    val actual = runReadActionBlocking {
      val parsed = CloudFormationParser.parse(file)
      TestUtil.renderProblems(file, parsed.problems) + System.lineSeparator() + TestUtil.nodeToString(parsed.root)
    }
    TestUtil.checkContent(
        File(myFixture.testDataPath, "$name.expected"),
        actual
    )
  }
}
