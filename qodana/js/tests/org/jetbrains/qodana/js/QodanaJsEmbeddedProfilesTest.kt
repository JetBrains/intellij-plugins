package org.jetbrains.qodana.js

import com.intellij.openapi.project.Project
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.loadAndUseProjectInLoadComponentStateMode
import com.intellij.testFramework.runInInitMode
import com.intellij.util.PlatformUtils
import kotlinx.coroutines.runBlocking
import org.jetbrains.qodana.staticAnalysis.profile.providers.QodanaEmbeddedProfile.QODANA_RECOMMENDED
import org.jetbrains.qodana.staticAnalysis.profile.providers.QodanaEmbeddedProfile.QODANA_STARTER
import org.jetbrains.qodana.staticAnalysis.profile.providers.QodanaEmbeddedProfilesProvider
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.nio.file.Paths

@TestApplication
class QodanaJsEmbeddedProfilesTest {
  @TempDir
  lateinit var tempDir: Path

  private fun doTest(task: suspend (Project) -> Unit) {
    runInInitMode {
      runBlocking {
        loadAndUseProjectInLoadComponentStateMode(tempDir, { Paths.get(it.path) }, task)
      }
    }
  }

  private val embeddedProfilesProvider = QodanaEmbeddedProfilesProvider()

  @Test
  fun testRecommendedOtherLinters() {
    doTest { project ->
      val recommended = embeddedProfilesProvider.provideProfile(QODANA_RECOMMENDED.profileName, project)!!
      assertEquals(recommended.name, QODANA_RECOMMENDED.profileName)
      assertFalse(recommended.getTools ("JsCoverageInspection", project).isEnabled)
      assertFalse(recommended.getTools ("ExceptionCaughtLocallyJS", project).isEnabled)
    }
  }

  @Test
  fun testRecommended() {
    val oldPrefix = System.getProperty(PlatformUtils.PLATFORM_PREFIX_KEY, PlatformUtils.IDEA_PREFIX)
    try {
      System.setProperty(PlatformUtils.PLATFORM_PREFIX_KEY, PlatformUtils.WEB_PREFIX)
      doTest { project ->
        val recommended = embeddedProfilesProvider.provideProfile(QODANA_RECOMMENDED.profileName, project)!!
        assertEquals(recommended.name, QODANA_RECOMMENDED.profileName)
        assertTrue(recommended.getTools ("JsCoverageInspection", project).isEnabled)
        assertTrue(recommended.getTools ("ExceptionCaughtLocallyJS", project).isEnabled)
      }
    }
    finally {
      System.setProperty(PlatformUtils.PLATFORM_PREFIX_KEY, oldPrefix)
    }
  }

  @Test
  fun testStarterOtherLinters() {
    doTest { project ->
      val recommended = embeddedProfilesProvider.provideProfile(QODANA_STARTER.profileName, project)!!
      assertEquals(recommended.name, QODANA_STARTER.profileName)
      assertFalse(recommended.getTools ("JsCoverageInspection", project).isEnabled)
      assertFalse(recommended.getTools ("ExceptionCaughtLocallyJS", project).isEnabled)
    }
  }

  @Test
  fun testStarter() {
    val oldPrefix = System.getProperty(PlatformUtils.PLATFORM_PREFIX_KEY, PlatformUtils.IDEA_PREFIX)
    try {
      System.setProperty(PlatformUtils.PLATFORM_PREFIX_KEY, PlatformUtils.WEB_PREFIX)
      doTest { project ->
        val recommended = embeddedProfilesProvider.provideProfile(QODANA_STARTER.profileName, project)!!
        assertEquals(recommended.name, QODANA_STARTER.profileName)
        assertTrue(recommended.getTools ("JsCoverageInspection", project).isEnabled)
        assertTrue(recommended.getTools ("ExceptionCaughtLocallyJS", project).isEnabled)
      }
    }
    finally {
      System.setProperty(PlatformUtils.PLATFORM_PREFIX_KEY, oldPrefix)
    }
  }
}