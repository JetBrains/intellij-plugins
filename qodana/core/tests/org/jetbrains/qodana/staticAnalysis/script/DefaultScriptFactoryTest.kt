package org.jetbrains.qodana.staticAnalysis.script

import com.intellij.testFramework.junit5.TestApplication
import org.jetbrains.qodana.staticAnalysis.QodanaTestFixture.Companion.runTest
import org.jetbrains.qodana.staticAnalysis.inspections.runner.QodanaConfigurationException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

@TestApplication
class DefaultScriptFactoryTest {

  @Test
  fun `createScript no parameters`() = runTest {
    buildScript("default")
  }

  @Test
  fun `createScript unknown parameter`() = runTest {
    val e = assertThrows<QodanaConfigurationException> {
      buildScript("default", "unknown" to "")
    }
    assertEquals("Script 'default' cannot handle parameter 'unknown'", e.message)
  }

  @Test
  fun `createScript unknown parameters`() = runTest {
    val e = assertThrows<QodanaConfigurationException> {
      buildScript("default", "unknown" to "", "p2" to "", "p3" to "")
    }
    assertEquals("Script 'default' cannot handle parameters 'unknown, p2, p3'", e.message)
  }
}
