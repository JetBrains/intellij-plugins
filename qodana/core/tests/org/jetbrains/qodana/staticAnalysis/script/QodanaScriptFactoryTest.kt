package org.jetbrains.qodana.staticAnalysis.script

import com.intellij.testFramework.junit5.TestApplication
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaScriptConfig
import org.jetbrains.qodana.staticAnalysis.inspections.runner.QodanaConfigurationException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

@TestApplication
class QodanaScriptFactoryTest {

  @Test
  fun `parseParameters default`() {
    val config = QodanaScriptFactory.parseConfigFromArgument("default")!!

    assertEquals(QodanaScriptConfig("default"), config)
  }

  @Test
  fun `parseParameters default with missing parameters`() {
    val e = assertThrows<QodanaConfigurationException> {
      QodanaScriptFactory.parseConfigFromArgument("default:")
    }
    assertEquals("Script parameters in '--script default:' must not be empty", e.message)
  }

  @Test
  fun `parseParameters default with some parameters`() {
    val e = assertThrows<QodanaConfigurationException> {
      QodanaScriptFactory.parseConfigFromArgument("default:parameters")
    }
    assertEquals("The 'default' script does not take parameters", e.message)
  }

  /** The name 'default-script' is not known; the name 'default' would be known, but it is not followed by a ':'. */
  @Test
  fun `parseParameters longer name`() {
    val config = QodanaScriptFactory.parseConfigFromArgument("default-script:parameters")

    assertEquals(null, config)
  }

  // Script names must be spelled out, they cannot be abbreviated.
  @Test
  fun `parseParameters abbreviated no parameters`() {
    val config = QodanaScriptFactory.parseConfigFromArgument("def")

    assertEquals(null, config)
  }

  // Script names must be spelled out, they cannot be abbreviated.
  @Test
  fun `parseParameters abbreviated some parameters`() {
    val config = QodanaScriptFactory.parseConfigFromArgument("def:parameters")

    assertEquals(null, config)
  }
}
