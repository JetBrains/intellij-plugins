package org.jetbrains.qodana.staticAnalysis.inspections.runner

import com.intellij.codeInspection.InspectionApplicationException
import com.intellij.testFramework.junit5.TestApplication
import org.jetbrains.qodana.staticAnalysis.qodanaFixture
import org.jetbrains.qodana.staticAnalysis.qodanaProjectFixture
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.io.path.createTempFile
import kotlin.io.path.deleteIfExists
import kotlin.io.path.writeText

@TestApplication
class QodanaInspectionProfileLoaderTest {
  companion object {
    private val projectFixture = qodanaProjectFixture()
  }

  private val qodana by qodanaFixture(projectFixture)
  private val project get() = qodana.project

  @Test
  fun `malformed yaml profile is a configuration error`() {
    val profileFile = createTempFile(suffix = ".yaml")
    try {
      profileFile.writeText("inspections: [unclosed")

      val e = assertThrows(QodanaConfigurationException::class.java) {
        QodanaInspectionProfileLoader(project).loadProfileByPath(profileFile.toString())
      }

      assertTrue(e.message!!.startsWith("Parse error in '$profileFile'"), e.message!!)
      assertTrue(e.cause is InspectionApplicationException)
    }
    finally {
      profileFile.deleteIfExists()
    }
  }
}
