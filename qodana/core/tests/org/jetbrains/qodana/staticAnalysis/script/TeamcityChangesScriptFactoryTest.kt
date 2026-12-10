package org.jetbrains.qodana.staticAnalysis.script

import com.intellij.testFramework.junit5.TestApplication
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

@TestApplication
class TeamcityChangesScriptFactoryTest {

  @Test
  fun `parseParameters without path`() {
    val factory = TeamCityChangesScriptFactory()

    val parameters = factory.parseParameters("")

    assertEquals(mapOf<String, String>(), parameters)
  }

  @Test
  fun `parseParameters with path`() {
    val factory = TeamCityChangesScriptFactory()

    val parameters = factory.parseParameters("/path/to/project")

    assertEquals(mapOf("path" to "/path/to/project"), parameters)
  }
}
