package com.intellij.aws.cloudformation.tests

import com.intellij.aws.cloudformation.CloudFormationInspections
import com.intellij.aws.cloudformation.CloudFormationParser
import com.intellij.aws.cloudformation.CloudFormationProblem
import com.intellij.aws.cloudformation.CloudFormationPsiUtils
import com.intellij.aws.cloudformation.inspections.JsonUnresolvedReferencesInspection
import com.intellij.aws.cloudformation.inspections.YamlUnresolvedReferencesInspection
import com.intellij.codeInspection.InspectionManager
import com.intellij.json.psi.JsonFile
import com.intellij.psi.PsiFile
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import org.jetbrains.yaml.psi.YAMLFile
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.File

@TestApplication
abstract class BaseInspectionTestCase(private val folder: String) {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)

  private fun getTestResultContent(psiFile: PsiFile): String {
    val filePath = psiFile.virtualFile.path
    println("Working on $filePath")

    if (!CloudFormationPsiUtils.isCloudFormationFile(psiFile)) {
      return "Not a cloudformation file $filePath"
    }

    val parsed = CloudFormationParser.parse(psiFile)
    if (parsed.root.resourcesNode == null) {
      return "Resources node"
    }

    val inspected = CloudFormationInspections.inspectFile(parsed)

    val unresolvedInspection = when (psiFile) {
      is YAMLFile -> YamlUnresolvedReferencesInspection()
      is JsonFile -> JsonUnresolvedReferencesInspection()
      else -> error("Unsupported psi file type ${psiFile.javaClass.simpleName} in $filePath")
    }

    val unresolvedReferenceProblems = unresolvedInspection
        .checkFile(psiFile, InspectionManager.getInstance(psiFile.project), true)!!
        .sortedBy { it.psiElement.textOffset }
        .map { CloudFormationProblem(it.psiElement, it.descriptionTemplate) }
    return TestUtil.renderProblems(psiFile, parsed.problems + inspected.problems + unresolvedReferenceProblems)
  }

  @Test
  fun testAll() {
    assumeTrue(false, "Test disabled")
    val testsPath = File(myFixture.testDataPath)
    assertTrue(testsPath.isDirectory, "Is not a directory: $testsPath")

    val list = (testsPath.listFiles() ?: emptyArray())
        .filter {
          !it.isDirectory &&
            !it.name.endsWith(".expected") &&
            !it.name.endsWith("swagger.yaml")
        }
    assertTrue(list.isNotEmpty(), "No files in $testsPath")

    val allPsiFiles = myFixture.configureByFiles(*list.map { it.name }.toTypedArray())
    assertTrue(allPsiFiles.size == list.size)

    for (psiFile in allPsiFiles) {
      val actualContent = getTestResultContent(psiFile)
      val expectFile = File(myFixture.testDataPath, "${File(psiFile.virtualFile.path).nameWithoutExtension}.expected")

      TestUtil.checkContent(expectFile, actualContent)
    }
  }

  @BeforeEach
  fun setUp() {
    myFixture.testDataPath = TestUtil.getTestDataPath(folder)
  }
}
