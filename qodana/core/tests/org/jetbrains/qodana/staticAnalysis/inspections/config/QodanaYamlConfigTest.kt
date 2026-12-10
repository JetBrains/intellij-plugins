package org.jetbrains.qodana.staticAnalysis.inspections.config

import com.intellij.idea.TestFor
import com.intellij.openapi.util.SystemInfo.isUnix
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.projectFixture
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.intellij.lang.annotations.Language
import org.junit.jupiter.api.Assumptions
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.fail
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.io.path.pathString
import kotlin.io.path.writeText

@TestApplication
class QodanaYamlConfigTest {
  companion object {
    private val projectFixture = projectFixture()
  }

  private val project get() = projectFixture.get()

  /**
   * When the inspection profile is specified by an absolute path,
   * it is kept as-is, as it can always be resolved later.
   */
  @Test
  @TestFor(issues = ["QD-4429"])
  fun `load with absolute profile path`() {
    Assumptions.assumeTrue(isUnix)
    writeQodanaYaml("""
      version: 1.0
      profile:
        path: /absolute
    """)

    val config = loadQodanaYaml()

    assertThat(config.profile.path).isEqualTo("/absolute")
  }

  /**
   * When the inspection profile is specified using a relative path,
   * the relative path is resolved early, when loading the file.
   * This is the last moment where the path of {@code qodana.yaml}
   * is still known.
   */
  @Test
  @TestFor(issues = ["QD-4429"])
  fun `load with relative profile path`() {
    writeQodanaYaml("""
      version: 1.0
      profile:
        path: relative
    """)

    val config = loadQodanaYaml()

    assertThat(config.profile.path).isEqualTo(Paths.get(project.basePath!!).resolve("relative").pathString)
  }

  /**
   * When the inspection profile is specified using its name instead
   * of its path, the path is not touched.
   */
  @Test
  @TestFor(issues = ["QD-4429"])
  fun `load with profile name`() {
    writeQodanaYaml("""
      version: 1.0
      profile:
        name: Profile Name
    """)

    val config = loadQodanaYaml()

    assertThat(config.profile.path).isEqualTo("")
    assertThat(config.profile.name).isEqualTo("Profile Name")
  }


  @Test
  @TestFor(issues = ["QD-15445"])
  fun `load dotnet cleanup profile`() {
    writeQodanaYaml("""
      version: 1.0
      fixesStrategy: cleanup
      dotnet:
        cleanupProfile: Custom Profile
    """)

    assertThat(loadQodanaYaml().dotnet?.cleanupProfile).isEqualTo("Custom Profile")
  }

  @Test
  @TestFor(issues = ["QD-15445"])
  fun `dotnet cleanup profile defaults to absent`() {
    writeQodanaYaml("""
      version: 1.0
      dotnet:
        solution: My.sln
    """)

    assertThat(loadQodanaYaml().dotnet?.cleanupProfile).isNull()
  }

  private fun writeQodanaYaml(@Language("YAML") yaml: String) =
    qodanaYamlPath().writeText(yaml.trimIndent())

  private fun loadQodanaYaml() = runBlocking {
    val projectPath = Paths.get(project.basePath!!)
    QodanaYamlReader.load(qodanaYamlPath())
      .getOrElse { fail(it) }.withAbsoluteProfilePath(projectPath, qodanaYamlPath())
  }

  private fun qodanaYamlPath(): Path {
    return Paths.get(project.basePath!!).resolve("qodana.yaml")
  }
}