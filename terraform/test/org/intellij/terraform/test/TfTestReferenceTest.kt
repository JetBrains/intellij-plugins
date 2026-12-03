package org.intellij.terraform.test

import com.intellij.openapi.application.readAction
import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import org.intellij.terraform.config.patterns.TfPsiPatterns
import org.intellij.terraform.hcl.psi.HCLBlock
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@TestApplication
internal class TfTestReferenceTest {
  val fileName: String = "base.$TF_TEST_EXTENSION"

  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)

  @Test
  fun testVariablesReference() {
    myFixture.addFileToProject("variables.tf", """
      variable "region" {
        type = string
      }
      variable "instance_count" {
        type = number
      }
    """.trimIndent())

    myFixture.configureByText(fileName, """
      variables {
        <caret>region = "us-east-1"
        instance_count = 3
      }
    """.trimIndent())

    val variable = timeoutRunBlocking {
      readAction {
        myFixture.getReferenceAtCaretPosition()?.resolve() as? HCLBlock
                       ?: throw AssertionError("Expected variable block")
      }
    }
    runReadActionBlocking {
      assertEquals("region", variable.name)
      assertTrue(TfPsiPatterns.VariableRootBlock.accepts(variable))
    }
  }

  @Test
  fun testVariablesReferenceBasedOnModuleSource() {
    myFixture.addFileToProject("credentials/variables.tf", """
      variable "access_key" {
        type = string
      }
    """.trimIndent())

    myFixture.configureByText(fileName, """
      run "credentials" {
        module {
          source = "./credentials"
        }
        variables {
          <caret>access_key = "test"
        }
      }
    """.trimIndent())

    val variable = timeoutRunBlocking {
      readAction {
        myFixture.getReferenceAtCaretPosition()?.resolve() as? HCLBlock
                       ?: throw AssertionError("Expected variable block")
      }
    }
    runReadActionBlocking {
      assertEquals("access_key", variable.name)

      val variableDirectory = variable.containingFile.virtualFile?.parent
      assertNotNull(variableDirectory)
      assertTrue(variableDirectory?.isDirectory == true, "Expected directory")
      assertEquals("credentials", variableDirectory?.name)

      assertTrue(TfPsiPatterns.VariableRootBlock.accepts(variable))
    }
  }
}
