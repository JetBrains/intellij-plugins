package com.intellij.aws.cloudformation.tests

import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.File

@TestApplication
class ReferencesTest {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)

  @BeforeEach
  fun setUp() {
    myFixture.testDataPath = TestUtil.getTestDataPath("references")
  }

  @Test
  fun testRefRange() {
    val file = myFixture.configureByFile("refRange.yaml")
    TestUtil.checkContent(
        File(myFixture.testDataPath, "refRange.yaml.expected"),
        runReadActionBlocking { TestUtil.renderReferences(file) }
    )
  }
}
