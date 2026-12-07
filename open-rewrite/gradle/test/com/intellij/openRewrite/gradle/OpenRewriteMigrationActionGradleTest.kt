package com.intellij.openRewrite.gradle

import com.intellij.gradle.testFramework.GradleTestVersions
import com.intellij.gradle.testFramework.fixtures.gradleFixture
import com.intellij.gradle.testFramework.fixtures.projectFixture
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.ActionPlaces
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.DataContext
import com.intellij.openapi.actionSystem.PlatformDataKeys
import com.intellij.openapi.actionSystem.ex.ActionUtil
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiManager
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.tempPathFixture
import org.gradle.util.GradleVersion
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.util.concurrent.Callable
import kotlin.time.Duration.Companion.minutes

@TestApplication
class OpenRewriteMigrationActionGradleTest {
  private val testRootFixture = tempPathFixture()
  private val testRoot by testRootFixture

  private val gradleFixture = gradleFixture(GradleVersion.version(GradleTestVersions.BASE_GRADLE_VERSION))
  private val gradle by gradleFixture

  private val projectFixture = gradleFixture.projectFixture(testRootFixture, numProjectSyncs = 0)
  private val myProject by projectFixture

  @Test
  fun testJakartaMigrateAction(): Unit = timeoutRunBlocking(timeout = 10.minutes) {
    val file = createProjectSubFile("build.gradle", """
      plugins {
          id 'java'
      }
      repositories {
          mavenCentral()
      }
      dependencies {
          implementation 'javax.inject:javax.inject:1'
      }
    """.trimIndent())
    gradle.linkProject(myProject, testRoot)
    doTestAction(true, true, getDataContext(file))
  }

  @Test
  fun testJakartaMigrateActionDisabled(): Unit = timeoutRunBlocking(timeout = 10.minutes) {
    val file = createProjectSubFile("build.gradle", """
      plugins {
          id 'java'
      }
      repositories {
          mavenCentral()
      }
      dependencies {
          implementation 'javax.inject:javax.inject:1'
          implementation 'jakarta.inject:jakarta.inject-api:1.0'
      }
    """.trimIndent())
    gradle.linkProject(myProject, testRoot)
    doTestAction(false, true, getDataContext(file))
  }

  @Test
  fun testMigrateActionDisabled(): Unit = timeoutRunBlocking(timeout = 10.minutes) {
    val file = createProjectSubFile("build.gradle", """
      plugins {
          id 'java'
      }
      repositories {
          mavenCentral()
      }
      dependencies {
      }
    """.trimIndent())
    gradle.linkProject(myProject, testRoot)
    doTestAction(false, false, getDataContext(file))
  }

  private fun createProjectSubFile(relativePath: String, content: String): VirtualFile {
    val file = testRoot.resolve(relativePath)
    Files.writeString(file, content)
    return LocalFileSystem.getInstance().refreshAndFindFileByNioFile(file)!!
  }

  private fun getDataContext(file: VirtualFile): DataContext {
    return DataContext { dataId ->
      when (dataId) {
        PlatformDataKeys.PROJECT.name -> myProject
        PlatformDataKeys.PSI_FILE.name -> PsiManager.getInstance(myProject).findFile(file)
        else -> null
      }
    }
  }

  private fun doTestAction(toolbarExpected: Boolean, popupExpected: Boolean, dataContext: DataContext) {
    ReadAction.nonBlocking(Callable {
      val action = ActionManager.getInstance().getAction("OpenRewrite.Migration.Action") ?: error("Migration action not found")

      val toolbarEvent = AnActionEvent.createFromAnAction(action, null, ActionPlaces.TOOLBAR, dataContext)
      ActionUtil.updateAction(action, toolbarEvent)
      assertEquals(toolbarExpected, toolbarEvent.presentation.isEnabledAndVisible)

      val popupEvent = AnActionEvent.createFromAnAction(action, null, ActionPlaces.POPUP, dataContext)
      ActionUtil.updateAction(action, popupEvent)
      assertEquals(popupExpected, popupEvent.presentation.isEnabledAndVisible)
    })
      .inSmartMode(myProject)
      .executeSynchronously()
  }
}