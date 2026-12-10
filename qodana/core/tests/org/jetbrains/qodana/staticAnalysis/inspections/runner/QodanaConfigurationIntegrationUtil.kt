package org.jetbrains.qodana.staticAnalysis.inspections.runner

import com.intellij.openapi.project.Project
import kotlinx.coroutines.CoroutineScope
import org.intellij.lang.annotations.Language
import org.jetbrains.annotations.TestOnly
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaConfig
import org.jetbrains.qodana.staticAnalysis.inspections.runner.startup.LoadedProfile
import org.jetbrains.qodana.staticAnalysis.inspections.runner.startup.PreconfiguredRunContextFactory
import org.jetbrains.qodana.staticAnalysis.script.QodanaScript
import org.jetbrains.qodana.staticAnalysis.script.QodanaSingleRunScript
import org.jetbrains.qodana.util.QodanaMessageReporter
import kotlin.io.path.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText

/** The script, the run context and the configuration that [buildScript] builds from the command line arguments. */
@TestOnly
data class ScriptEnv(
  val script: QodanaScript,
  val runContext: QodanaRunContext,
  val config: QodanaConfig,
  val app: QodanaInspectionApplication,
)

/**
 * Writes [projectFiles] to the directory of [testProject], and builds the Qodana script for [cliArgs].
 *
 * Each pair of [projectFiles] is a path relative to the project directory and the file content.
 */
@TestOnly
suspend fun buildScript(
  cliArgs: List<String>,
  testProject: Project,
  projectFiles: List<Pair<String, String>>,
  scope: CoroutineScope
): ScriptEnv {
  for ((path, content) in projectFiles) {
    val file = Path("${testProject.basePath}/$path")
    file.parent.createDirectories()
    file.writeText(content)
  }
  val app = QodanaInspectionApplicationFactory().buildApplication(cliArgs)!!
  val loadedProfile = LoadedProfile.load(app.config, testProject, QodanaMessageReporter.DEFAULT)
  val contextFactory = PreconfiguredRunContextFactory(app.config, QodanaMessageReporter.DEFAULT, testProject, loadedProfile, )
  val runner = app.constructQodanaRunner(contextFactory)

  val script = runner.script
  val scriptContextFactory = (script as? QodanaSingleRunScript)?.runContextFactory ?: contextFactory

  return ScriptEnv(script, scriptContextFactory.openRunContext(scope), app.config, app)
}

/** A locked inspection profile with the name `empty`. */
@Language("XML")
val emptyXML: String = """
  <component name="InspectionProjectProfileManager">
      <profile version="1.0" is_locked="true">
          <option name="myName" value="empty" />
      </profile>
  </component>
""".trimIndent()

/** An inspection profile with the name `default.name.conventions`. It enables one naming inspection. */
@Language("XML")
val conventionsXML: String = """
  <component name="InspectionProjectProfileManager">
      <profile version="1.0">
          <option name="myName" value="default.name.conventions" />
          <inspection_tool class="ExceptionNameDoesntEndWithException" enabled="true" level="WARNING" enabled_by_default="true">
              <scope name="Project Files" level="WARNING" enabled="true" />
          </inspection_tool>
      </profile>
  </component>
""".trimIndent()
