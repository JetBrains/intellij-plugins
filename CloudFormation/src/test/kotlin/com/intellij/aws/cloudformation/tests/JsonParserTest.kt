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
class JsonParserTest {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)

  @BeforeEach
  fun setUp() {
    myFixture.testDataPath = TestUtil.getTestDataPath("parser/json")
  }

  @Test
  fun testFile1() = runTest("file1")
  @Test
  fun testWrongResources() = runTest("wrongResources")

  private fun runTest(name: String) {
    val file = myFixture.configureByFile("$name.template")
    val actual = runReadActionBlocking {
      val parsed = CloudFormationParser.parse(file)
      TestUtil.renderProblems(file, parsed.problems)
    }
    TestUtil.checkContent(
        File(myFixture.testDataPath, "$name.expected"),
        actual
    )
  }
}
