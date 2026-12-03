package org.intellij.terraform.hcl.editor

import com.intellij.openapi.actionSystem.IdeActions
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import org.junit.jupiter.api.Test

@TestApplication
class HCLEnterInLineCommentHandlerTest {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)

  @Test
  fun testLineHashComment() {
    myFixture.configureByText("main.tf", """
      // Here are <caret> end-of-line comments
      provider "docker" {
        host = "npipe:////./pipe/docker_engine"
      }
    """.trimIndent())
    myFixture.performEditorAction(IdeActions.ACTION_EDITOR_ENTER)
    myFixture.checkResult("""
      // Here are 
      // end-of-line comments
      provider "docker" {
        host = "npipe:////./pipe/docker_engine"
      }
    """.trimIndent())
  }

  @Test
  fun testDoubleSlashComment() {
    myFixture.configureByText("main.tf", """
      # Another test <caret> end-of-line comments
      terraform {
        required_providers {}
      }
    """.trimIndent())
    myFixture.performEditorAction(IdeActions.ACTION_EDITOR_ENTER)
    myFixture.checkResult("""
      # Another test 
      # end-of-line comments
      terraform {
        required_providers {}
      }
    """.trimIndent())
  }
}