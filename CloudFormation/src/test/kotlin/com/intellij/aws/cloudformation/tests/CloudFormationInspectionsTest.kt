package com.intellij.aws.cloudformation.tests

import com.intellij.aws.cloudformation.CloudFormationInspections
import com.intellij.aws.cloudformation.CloudFormationParser
import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.File

@TestApplication
class CloudFormationInspectionsTest {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)

  @BeforeEach
  fun setUp() {
    myFixture.testDataPath = TestUtil.getTestDataPath("inspections")
  }

  @Test
  fun testNoOutputs() = inspectionsTest("noOutputs.template")
  @Test
  fun testMaxOutputs() {
    CloudFormationInspections.customMaxMetadataOutputs = 60
    try {
      inspectionsTest("maxOutputs.template")
    } finally {
      CloudFormationInspections.customMaxMetadataOutputs = -1
    }
  }

  @Test
  fun testNoResourcesSection() = inspectionsTest("noResourcesSection.template")
  @Test
  fun testNoResources() = inspectionsTest("noResources.template")

  fun inspectionsTest(fileName: String) {
    val file = myFixture.configureByFile(fileName)

    val parsed = runReadActionBlocking { CloudFormationParser.parse(file) }
    assertThat(parsed.problems).isEmpty()

    val actualProblemsString = runReadActionBlocking {
      val actualProblems = CloudFormationInspections.inspectFile(parsed)
      TestUtil.renderProblems(file, actualProblems.problems)
    }

    TestUtil.checkContent(File(myFixture.testDataPath, fileName.removeSuffix(".template") + ".expected"), actualProblemsString)
  }
}
