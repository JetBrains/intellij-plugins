package com.intellij.lang.javascript.linter.eslint

import com.intellij.ide.actionsOnSave.ActionsOnSaveConfigurable
import com.intellij.lang.javascript.linter.eslint.standardjs.StandardJSConfiguration
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.projectFixture
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/**
 * The 'Actions on Save' page reads the ESLint and StandardJS configurations on the EDT.
 * So the page must create them in [ActionsOnSaveConfigurable.prepareInBackground] (WEB-78877).
 */
@TestApplication
class EslintActionsOnSavePageTest {
  companion object {
    private val projectFixture = projectFixture()
  }

  private val project get() = projectFixture.get()

  @Test
  fun `prepareInBackground creates the configurations`() {
    assertNull(project.getServiceIfCreated(EslintConfiguration::class.java),
               "precondition: the ESLint configuration was already created during test setup")
    assertNull(project.getServiceIfCreated(StandardJSConfiguration::class.java),
               "precondition: the StandardJS configuration was already created during test setup")

    ActionsOnSaveConfigurable(project).prepareInBackground()

    assertNotNull(project.getServiceIfCreated(EslintConfiguration::class.java),
                  "the page must create the ESLint configuration on a background thread (WEB-78877)")
    assertNotNull(project.getServiceIfCreated(StandardJSConfiguration::class.java),
                  "the page must create the StandardJS configuration on a background thread (WEB-78877)")
  }
}
