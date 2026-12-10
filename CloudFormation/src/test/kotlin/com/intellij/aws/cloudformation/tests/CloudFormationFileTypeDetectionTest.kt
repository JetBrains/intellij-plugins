package com.intellij.aws.cloudformation.tests

import com.intellij.aws.cloudformation.CloudFormationPsiUtils
import com.intellij.json.psi.JsonFile
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.fileTypes.PlainTextFileType
import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiManager
import com.intellij.testFramework.fixtures.impl.CodeInsightTestFixtureImpl
import com.intellij.testFramework.junit5.TestApplication
import org.jetbrains.yaml.psi.YAMLFile
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@TestApplication
class CloudFormationFileTypeDetectionTest {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)

  @Test
  fun `test some random file`() =
    assertNotCloudFormationFile("my1.some_random_extension", "Nothing about CloudFormation")

  @Test
  fun `test yaml file without cloudFormation content`() =
    assertNotCloudFormationFile("my1.yaml", "Nothing about CloudFormation")

  @Test
  fun `test yaml file with cloudFormation format version`() =
    assertCloudFormationFile("my2.yaml", """
      Parameters:
      AWSTemplateFormatVersion: '2010-09-09'
    """.trimIndent()) { file -> assertTrue(file is YAMLFile, "File: $file instead of Yaml") }

  @Test
  fun `test template file with format version and yaml format`() =
    assertCloudFormationFile("my2.template", """
      Parameters:
      AWSTemplateFormatVersion: '2010-09-09'
    """.trimIndent()) { file -> assertTrue(file is YAMLFile, "File: $file instead of Yaml") }

  @Test
  fun `test json file without cloudFormation content`() =
    assertNotCloudFormationFile("my1.json", "{}")

  @Test
  fun `test json file with cloudFormation format version`() =
    assertCloudFormationFile("my2.json", """
      {
        "AWSTemplateFormatVersion": "2010-09-09",
        "Resources": ["XXX"]
      }
    """.trimIndent()) { file -> assertTrue(file is JsonFile, "File: $file instead of Json") }

  @Test
  fun `test template file with format version and json format`() =
    assertCloudFormationFile("my2.template", """
      {
        "AWSTemplateFormatVersion": "2010-09-09",
        "Resources": ["XXX"]
      }
    """.trimIndent()) { file -> assertTrue(file is JsonFile, "File: $file instead of Json") }

  @Test
  fun `test plain text template file with format version and json format`() {
    mapTemplateExtensionToPlainText()
    assertCloudFormationFile("my2.template", """
      {
        "AWSTemplateFormatVersion": "2010-09-09",
        "Resources": ["XXX"]
      }
    """.trimIndent()) { file -> assertTrue(file is JsonFile, "File: $file instead of Json") }
  }

  @Test
  fun `test plain template file with format version and yaml format`() {
    mapTemplateExtensionToPlainText()
    assertCloudFormationFile("my2.template", """
      Parameters:
      AWSTemplateFormatVersion: '2010-09-09'
    """.trimIndent()) { file -> assertTrue(file is YAMLFile, "File: $file instead of Yaml") }
  }

  private fun mapTemplateExtensionToPlainText() {
    CodeInsightTestFixtureImpl.associateExtensionTemporarily(PlainTextFileType.INSTANCE, "template", myFixture.testRootDisposable)
  }

  private fun assertNotCloudFormationFile(fileName: String, fileText: String, check: (PsiFile) -> Unit = {}) {
    val virtualFile = myFixture.addFileToProject(fileName, fileText).virtualFile
    val document = runReadActionBlocking { FileDocumentManager.getInstance().getDocument(virtualFile)!! }
    val file = FileDocumentManager.getInstance().getFile(document)
    assertNotNull(file)

    val psiFile = runReadActionBlocking { PsiManager.getInstance(myFixture.project).findFile(file!!) }
    assertNotNull(psiFile, "Can't get psi file for file name '$fileName' with text '$fileText'")

    if (runReadActionBlocking { CloudFormationPsiUtils.isCloudFormationFile(psiFile!!) }) {
      assertNotNull(psiFile, "A cloudFormation file, while it should not be. file name '$fileName' with text '$fileText'")
    }

    try {
      check(psiFile!!)
    } catch (t: Throwable) {
      throw AssertionError("Failed check, file name '$fileName' with text '$fileText'. Cause: ${t.message}", t)
    }
  }

  private fun assertCloudFormationFile(fileName: String, fileText: String, check: (PsiFile) -> Unit = {}) {
    val virtualFile = myFixture.addFileToProject(fileName, fileText).virtualFile
    val document = runReadActionBlocking { FileDocumentManager.getInstance().getDocument(virtualFile)!! }
    val file = FileDocumentManager.getInstance().getFile(document)
    assertNotNull(file)

    val psiFile = runReadActionBlocking { PsiManager.getInstance(myFixture.project).findFile(file!!) }
    assertNotNull(psiFile, "Can't get psi file for file name '$fileName' with text '$fileText'")

    if (!runReadActionBlocking { CloudFormationPsiUtils.isCloudFormationFile(psiFile!!) }) {
      assertNotNull(psiFile, "Not a CloudFormation file '$fileName' with text '$fileText'")
    }

    try {
      check(psiFile!!)
    } catch (t: Throwable) {
      throw AssertionError("Failed check, file name '$fileName' with text '$fileText'. Cause: ${t.message}", t)
    }
  }
}
