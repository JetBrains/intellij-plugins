package org.jetbrains.qodana.staticAnalysis.inspections.runner

import com.intellij.codeInspection.ex.InspectionProfileImpl
import com.intellij.idea.IJIgnore
import com.intellij.openapi.Disposable
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.registry.Registry
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.TestDisposable
import com.intellij.testFramework.junit5.fixture.projectFixture
import org.assertj.core.api.Assertions.assertThat
import org.jetbrains.qodana.registry.QodanaRegistry.SCOPE_EXTENDING_ENABLE_KEY
import org.jetbrains.qodana.staticAnalysis.QodanaTestFixture
import org.jetbrains.qodana.staticAnalysis.scopes.InspectionToolScopeExtender
import org.jetbrains.qodana.staticAnalysis.scopes.QodanaScopeExtenderProvider
import org.jetbrains.qodana.staticAnalysis.script.scoped.REVERSE_SCOPED_SCRIPT_NAME
import org.jetbrains.qodana.staticAnalysis.script.scoped.Stage
import org.jetbrains.qodana.staticAnalysis.testFramework.reinstantiateInspectionRelatedServices
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@IJIgnore(issue = "QD-13593")
@TestApplication
class QodanaReverseScopedScriptConfigurationIntegrationTest {
  private val projectFixture = projectFixture(openAfterCreation = true)
  private val project get() = projectFixture.get()

  @TestDisposable
  lateinit var testRootDisposable: Disposable

  @BeforeEach
  fun setUp() {
    val initInspections = InspectionProfileImpl.INIT_INSPECTIONS
    InspectionProfileImpl.INIT_INSPECTIONS = true
    Disposer.register(testRootDisposable) {
      InspectionProfileImpl.INIT_INSPECTIONS = initInspections
    }
    val registryValue = Registry.get(SCOPE_EXTENDING_ENABLE_KEY)
    registryValue.setValue(true)
    Disposer.register(testRootDisposable) {
      registryValue.resetToDefault()
    }
    reinstantiateInspectionRelatedServices(project, testRootDisposable)
    InspectionToolScopeExtender.EP_NAME.point.registerExtension(InspectionToolScopeExtenderMock, testRootDisposable)
    QodanaScopeExtenderProvider.EP_NAME.point.registerExtension(QodanaScopeExtenderProviderMock, testRootDisposable)
  }

  @Test
  fun `scoped with empty scope`() {
    val extendedScope = buildExtendedScope("""
      {
        "files" : []
      }
    """.trimIndent())
    assertThat(extendedScope).isEmpty()
  }

  @Test
  fun `scoped with extended scope`() {
    val extendedScope = buildExtendedScope("""
      {
        "files" : [ {
          "path" : "A.java",
          "added" : [ ],
          "deleted" : [ ]
        }]
      }
    """.trimIndent())
    assertThat(extendedScope).doesNotContain("A.java")
    assertThat(extendedScope).contains("B.java")
    assertThat(extendedScope).doesNotContain("C.java")
  }

  @Test
  fun `scoped with extended scope by multi files`() {
    val extendedScope = buildExtendedScope("""
      {
        "files" : [{
            "path" : "A.java",
            "added" : [ ],
            "deleted" : [ ]
          },
          {
            "path" : "B.java",
            "added" : [ ],
            "deleted" : [ ]
          }
        ]
      }
    """.trimIndent())
    assertThat(extendedScope).doesNotContain("A.java")
    assertThat(extendedScope).doesNotContain("B.java")
    assertThat(extendedScope).contains("C.java")
  }

  @Test
  fun `scoped with disabled extending inspection on one file`() {
    val extendedScope = buildExtendedScope("""
      {
        "files" : [{
            "path" : "A.java",
            "added" : [ ],
            "deleted" : [ ]
          },
          {
            "path" : "B.java",
            "added" : [ ],
            "deleted" : [ ]
          }
        ]
      }
    """.trimIndent(), fileToIgnore = "B.java")
    // A.java -> B.java. B.java should not be included in extendedScope even though no extenders are enabled on it
    // Since B.java is not included in extendedScope, it is not being processed, so C.java doesn't get there as well.
    assertThat(extendedScope).isEmpty()
  }

  @Test
  fun `scoped with non referenced file`() {
    val extendedScope = buildExtendedScope("""
      {
        "files" : [{
            "path" : "C.java",
            "added" : [ ],
            "deleted" : [ ]
          }]
      }
    """.trimIndent())
    assertThat(extendedScope).isEmpty()
  }

  @Test
  fun `scoped with non extending inspection profile`() {
    val extendedScope = buildExtendedScope("""
      {
        "files" : [{
            "path" : "A.java",
            "added" : [ ],
            "deleted" : [ ]
          }]
      }
    """.trimIndent(), inspectionToInclude = "unused")
    assertThat(extendedScope).isEmpty()
  }

  @Test
  fun `scoped being read from file with empty extended files`() {
    val extendedScope = buildExtendedScope("""
      {
        "files" : [{
            "path" : "A.java",
            "added" : [ ],
            "deleted" : [ ]
          }],
        "extendedFiles" : []
      }
    """.trimIndent(), stage = Stage.OLD.name)
    assertThat(extendedScope).isEmpty()
  }

  @Test
  fun `scoped being read from file and non existing purged`() {
    val extendedScope = buildExtendedScope("""
      {
        "files" : [{
            "path" : "A.java",
            "added" : [ ],
            "deleted" : [ ]
          }],
        "extendedFiles" : [{
            "path" : "B.java",
            "extenders" : [ "foo", "bar" ]
          }, {
            "path" : "IDontExist.java",
            "extenders" : [ "foo", "bar" ]
          }]
      }
    """.trimIndent(), stage = Stage.OLD.name)
    assertThat(extendedScope).hasSize(1)
    assertThat(extendedScope).contains("B.java")
  }

  private fun buildExtendedScope(scopeFileText: String, inspectionToInclude: String = "ConstantValue", fileToIgnore: String = "", stage: String = Stage.NEW.name): Collection<String> {
    val testProjectPath = project.basePath

    val qodanaYAML = """
      version: 1.0
      profile:
        path: profile.yaml
      script:
        name: $REVERSE_SCOPED_SCRIPT_NAME
        parameters:
          scope-file: scope
          stage: $stage
      runPromoInspections: false
      disableSanityInspections: true
    """.trimIndent()
    val ignorePart = if (fileToIgnore.isNotEmpty()) """
          ignore:
            - "$fileToIgnore"
    """.trim() else ""

    val profileYAML = """
      inspections:
        - group: ALL
          enabled: false
        - inspection: $inspectionToInclude
          enabled: true
          ${ignorePart}
    """.trimIndent()

    val projectFiles = listOf(
      "qodana.yaml" to qodanaYAML,
      "profile.yaml" to profileYAML,
      "scope" to scopeFileText,
      "A.java" to "class A {}",
      "B.java" to "class B {}",
      "C.java" to "class C {}",
    )

    val cliArgs = listOf(
      "$testProjectPath",
      "$testProjectPath/out")

    val additionalFiles = mutableSetOf<String>()
    QodanaTestFixture.runTest {
      val script = buildScript(cliArgs, project, projectFiles, this)
      additionalFiles.addAll(script.runContext.getAdditionalFiles())
    }
    return additionalFiles
  }

  private fun QodanaRunContext.getAdditionalFiles() = when(this) {
    is QodanaRunIncrementalContext -> scopeExtended.keys.map { it.name }
    else -> emptyList()
  }
}
