package org.jetbrains.qodana.php

import com.intellij.openapi.application.PluginPathManager
import com.intellij.openapi.application.edtWriteAction
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import com.jetbrains.php.config.PhpLanguageLevel
import com.jetbrains.php.config.PhpProjectConfigurationFacade
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaPhpConfig
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaProfileConfig
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerFixture
import org.jetbrains.qodana.staticAnalysis.testFramework.qodanaRunnerProjectFixture
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import java.nio.file.Paths

@TestDataPath($$"$CONTENT_ROOT/../test-data/QodanaPhpRunnerTest")
@TestApplication
class QodanaPhpRunnerTest {
  companion object {
    private val projectFixture = qodanaRunnerProjectFixture()
  }

  private val qodana by qodanaRunnerFixture(projectFixture, testData = Paths.get(PluginPathManager.getPluginHomePath("qodana"), "php", "test-data"))

  @AfterEach
  fun resetPhpLanguageLevel(): Unit = timeoutRunBlocking {
    edtWriteAction {
      PhpProjectConfigurationFacade.getInstance(projectFixture.get()).languageLevel = PhpLanguageLevel.DEFAULT
    }
  }

  private fun configurePhpVersion(phpVersion: String = "8.0") {
    qodana.updateQodanaConfig {
      it.copy(php = QodanaPhpConfig(phpVersion))
    }
  }

  @Test
  fun testPhpConstructorStyle() {
    configurePhpVersion()
    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.named("qodana.single:PhpConstructorStyleInspection"),
      )
    }
    qodana.runBeforeAnalysis { config, project ->
      QodanaUpdatePhpLanguageLevel().configureForQodana(config, project)
    }
    qodana.runAnalysis()
    qodana.assertSarifResults()
  }

  @Test
  fun testPhpConstructorStyleOldPhp() {
    configurePhpVersion("5.3.0")
    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.named("qodana.single:PhpConstructorStyleInspection"),
      )
    }
    qodana.runBeforeAnalysis { config, project ->
      QodanaUpdatePhpLanguageLevel().configureForQodana(config, project)
    }
    qodana.runAnalysis()
    qodana.assertSarifResults()
  }

  @Test
  fun testVulnerablePhp() {
    configurePhpVersion()
    qodana.updateQodanaConfig {
      it.copy(
        profile = QodanaProfileConfig.named("qodana.single:PhpVulnerablePathsInspection"),
        disableSanityInspections = true,
        runPromoInspections = false
      )
    }
    qodana.runAnalysis()
    qodana.assertSarifResults()
  }
}
