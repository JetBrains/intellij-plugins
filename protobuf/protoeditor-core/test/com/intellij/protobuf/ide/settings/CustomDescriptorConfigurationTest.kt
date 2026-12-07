package com.intellij.protobuf.ide.settings

import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import org.junit.jupiter.api.Test

@TestApplication
internal class CustomDescriptorConfigurationTest {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)

  @Test
  fun `test options declared in custom descriptor completion`(): Unit = timeoutRunBlocking {
    myFixture.addFileToProject("/NewDescriptor.proto", """
      syntax = "proto2";
      
      message FileOptions {
        optional string CUSTOM_TEST_OPTION_1 = true;
        optional string CUSTOM_TEST_OPTION_2 = false;
      }
    """.trimIndent())
    PbProjectSettings.getInstance(myFixture.project).apply {
      isIncludeContentRoots = true
      // the file is located directly under the test content root -> must be detected
      descriptorPath = "/NewDescriptor.proto"
    }

    myFixture.configureByText("test.proto", """
      syntax = "proto2";
      
      option CUSTOM_<caret>
    """.trimIndent())
    myFixture.testCompletionVariants("test.proto", "CUSTOM_TEST_OPTION_1", "CUSTOM_TEST_OPTION_2")
  }
}