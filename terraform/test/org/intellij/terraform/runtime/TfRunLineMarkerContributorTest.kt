// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.runtime

import com.intellij.execution.RunManager
import com.intellij.execution.RunnerAndConfigurationSettings
import com.intellij.execution.lineMarker.RunLineMarkerContributor.Info
import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.openapi.vfs.toNioPathOrNull
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.ui.IconManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.fail
import javax.swing.Icon

@TestApplication
internal class TfRunLineMarkerContributorTest {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by tfRunConfigurationFixture(projectFixture)

  private val warnedRunIcon: Icon =
    IconManager.getInstance().createLayered(AllIcons.RunConfigurations.TestState.Run, AllIcons.Nodes.WarningMark)

  @Test
  fun testSimpleLineMarker() {
    val info = assertRunLineMarkerIcon("simple.tf")
    runActionsAndCheckNames(info?.actions)
  }

  @Test
  fun testLineMarkerWithComment() {
    val info = assertRunLineMarkerIcon("with_comment.tf")

    testRunConfigActions(info?.actions)
    runActionsAndCheckNames(info?.actions)

    val gutter = myFixture.findGutter("with_comment.tf")
    assertNotNull(gutter)
    assertEquals(warnedRunIcon, gutter?.icon)
  }

  @Test
  fun testLineMarkerWithWholeCommented() {
    val gutter = myFixture.findGutter("whole_commented.tf")
    assertNull(gutter)

    val gutters = myFixture.findAllGutters("whole_commented.tf")
    assertThat(gutters).isEmpty()
  }

  @Test
  fun testNotDuplicatedRunConfig() {
    val info = assertRunLineMarkerIcon("with_duplicated.tf")
    runActionsAndCheckNames(info?.actions)

    myFixture.type(" ")
    val updatedGutter = runReadActionBlocking { myFixture.file.findElementAt(myFixture.caretOffset)?.let { TfRunLineMarkerContributor().getInfo(it) } }
    if (updatedGutter == null) {
      fail("Info of RunLineMarker not should be empty")
      return
    }
    assertEquals(info?.actions?.size, updatedGutter.actions.size)
  }

  private fun assertRunLineMarkerIcon(fileName: String): Info? {
    myFixture.configureFromExistingVirtualFile(myFixture.copyFileToProject(fileName, "src/$fileName"))
    val file = myFixture.file
    val info = runReadActionBlocking { file.findElementAt(myFixture.caretOffset)?.let { TfRunLineMarkerContributor().getInfo(it) } }
    if (info == null) {
      fail("Info of RunLineMarker not should be empty")
    }

    assertEquals(warnedRunIcon, info?.icon)
    return info
  }

  private fun runActionsAndCheckNames(actions: Array<AnAction>?) {
    assertEquals(actions?.last()?.templateText, "Edit Configurations…")

    val templateActions = actions?.take(5)
    val presentations = timeoutRunBlocking { withContext(Dispatchers.EDT) { templateActions?.map { myFixture.testAction(it) } } }
    assertEquals(presentations?.size, runTemplateConfigActionsName.size)

    runTemplateConfigActionsName.forEachIndexed { index, name ->
      assertEquals(name, presentations?.get(index)?.text)
    }
  }

  private fun testRunConfigActions(actions: Array<AnAction>?) {
    actions ?: return
    val runManager = RunManager.getInstance(myFixture.project)
    assertThat(runManager.allSettings).isEmpty()

    val initAction = timeoutRunBlocking { withContext(Dispatchers.EDT) { myFixture.testAction(actions.first()) } }
    assertNull(initAction.icon)
    assertEquals("Init src", initAction.text)
    testTfConfiguration(runManager.allSettings.first(), TfCommand.INIT)
    assertEquals(1, runManager.allSettings.size)

    val applyAction = timeoutRunBlocking { withContext(Dispatchers.EDT) { myFixture.testAction(actions[3]) } }
    assertNull(applyAction.icon)
    assertEquals(applyAction.text, "Apply src")
    testTfConfiguration(runManager.allSettings.first(), TfCommand.APPLY)
    assertEquals(2, runManager.allSettings.size)
  }

  private fun testTfConfiguration(settings: RunnerAndConfigurationSettings, mainCommand: TfCommand) {
    val configuration = settings.configuration
    assertInstanceOf(TfRunConfiguration::class.java, configuration)
    configuration as TfRunConfiguration

    assertEquals(mainCommand.command, configuration.programParameters)
    assertEquals("${myFixture.file.virtualFile.parent.toNioPathOrNull()}", configuration.workingDirectory)
    assertTrue(configuration.envs.isEmpty())
  }
}

private val runTemplateConfigActionsName = listOf("Init src", "Validate src", "Plan src", "Apply src", "Destroy src")