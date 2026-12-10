package com.intellij.prettierjs.unit

import com.intellij.ide.actionsOnSave.ActionsOnSaveConfigurable
import com.intellij.prettierjs.PrettierConfiguration
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.projectFixture
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/**
 * The 'Actions on Save' page reads the Prettier configuration on the EDT.
 * So the page must create it in [ActionsOnSaveConfigurable.prepareInBackground] (WEB-78877).
 */
@TestApplication
class PrettierActionsOnSavePageTest {
  companion object {
    private val projectFixture = projectFixture()
  }

  private val project get() = projectFixture.get()

  @Test
  fun `prepareInBackground creates the configuration`() {
    assertNull(project.getServiceIfCreated(PrettierConfiguration::class.java),
               "precondition: the Prettier configuration was already created during test setup")

    ActionsOnSaveConfigurable(project).prepareInBackground()

    assertNotNull(project.getServiceIfCreated(PrettierConfiguration::class.java),
                  "the page must create the Prettier configuration on a background thread (WEB-78877)")
  }
}
