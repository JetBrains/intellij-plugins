package com.intellij.aws.cloudformation.tests

import com.intellij.aws.cloudformation.CloudFormationPsiUtils
import com.intellij.aws.cloudformation.references.CloudFormationReferenceBase
import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.openapi.fileTypes.FileTypeManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.io.FileUtil
import com.intellij.openapi.util.text.StringUtil
import com.intellij.openapi.vfs.StandardFileSystems
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFileFactory
import com.intellij.psi.PsiNamedElement
import com.intellij.psi.PsiRecursiveElementVisitor
import com.intellij.psi.PsiReference
import com.intellij.psi.impl.source.resolve.reference.impl.PsiMultiReference
import com.intellij.testFramework.junit5.fixture.TestFixture
import com.intellij.testFramework.junit5.fixture.testFixture
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.fail
import java.io.File

/**
 * Checks the resolve of the references of the [myReferenceClass] class in a file of [testDataRoot].
 */
class ResolveTestFixture(
  private val project: Project,
  private val myReferenceClass: Class<*>,
  private val testDataRoot: File,
) {

  fun assertEntityResolve(testName: String, vararg entityNames: Any) {
    val targetFile = File(project.basePath, testName)
    FileUtil.copy(File(testDataRoot, testName), targetFile)

    val vFile = StandardFileSystems.local().refreshAndFindFileByPath(targetFile.absolutePath)!!

    var fileText = StringUtil.convertLineSeparators(VfsUtil.loadText(vFile))

    val fileName = vFile.name

    val offsets = ArrayList<Int>()
    while (true) {
      val offset = fileText.indexOf(MARKER)
      if (offset < 0) {
        break
      }

      fileText = fileText.substring(0, offset) + fileText.substring(offset + MARKER.length)
      offsets.add(offset)
    }

    assertTrue(offsets.size > 0, "Test input must contain one or more " + MARKER + "markers")
    assertEquals(entityNames.size.toLong(), offsets.size.toLong(), "Number of assertions and markers differs")

    val fileType = FileTypeManager.getInstance().getFileTypeByFile(vFile)
    val visitor = runReadActionBlocking {
      val myFile = PsiFileFactory.getInstance(project).createFileFromText(fileName, fileType, fileText)
      assertFalse(
          ErrorUtil.containsError(myFile),
          "File " + myFile.name + " contains error(s)")
      assertTrue(CloudFormationPsiUtils.isCloudFormationFile(myFile))

      for (i in offsets.indices) {
        val rawRef = myFile.findReferenceAt(offsets[i]) ?: throw AssertionError("Reference not found at marker #${i + 1}")

        val ref: PsiReference
        if (rawRef is PsiMultiReference) {
          ref = rawRef.references.filterIsInstance<CloudFormationReferenceBase>().single()
        } else {
          ref = rawRef
        }

        assertTrue(myReferenceClass.isAssignableFrom(ref.javaClass),
            "Ref should be " + myReferenceClass.name +
            ", but got " + ref.javaClass.name)

        val resolved = ref.resolve()
        val expectedEntity = entityNames[i]

        if (expectedEntity === NotResolved) {
          if (resolved != null) {
            fail<Unit>("Ref #" + (i + 1) + " should be unresolved, but resolved to " + resolved.text)
          }
        } else {
          if (resolved == null) {
            fail<Unit>("Ref #" + (i + 1) + " is unresolved")
          }

          val namedResolved = resolved as? PsiNamedElement
          if (namedResolved == null) {
            fail<Unit>("Ref #" + (i + 1) + " should be named element")
          }

          if (expectedEntity != namedResolved!!.name) {
            fail<Unit>("Wrong resolve result, should resolve to " + expectedEntity + ", but got " + namedResolved.name)
          }
        }
      }

      ReferencesCollectorElementVisitor().also { myFile.accept(it) }
    }

    if (visitor.myResult.size > entityNames.size) {
      fail<Unit>("More references found in file")
    } else if (visitor.myResult.size < entityNames.size) {
      fail<Unit>("Less references found in file?")
    }
  }

  private inner class ReferencesCollectorElementVisitor : PsiRecursiveElementVisitor() {
    val myResult = ArrayList<PsiReference>()

    override fun visitElement(element: PsiElement) {
      super.visitElement(element)

      for (reference in element.references) {
        if (!myReferenceClass.isAssignableFrom(reference.javaClass)) {
          continue
        }

        myResult.add(reference)
      }
    }
  }

  companion object {
    val MARKER = "<ref>"
    val NotResolved = Object()
  }
}

/**
 * Creates a [ResolveTestFixture] on the project of [projectFixture].
 */
fun resolveTestFixture(projectFixture: TestFixture<Project>, referenceClass: Class<*>, testDataRoot: File): TestFixture<ResolveTestFixture> =
  testFixture("resolveTestFixture") {
    initialized(ResolveTestFixture(projectFixture.init(), referenceClass, testDataRoot)) {}
  }
