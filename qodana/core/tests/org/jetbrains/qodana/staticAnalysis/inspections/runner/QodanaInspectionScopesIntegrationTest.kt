package org.jetbrains.qodana.staticAnalysis.inspections.runner

import com.intellij.codeInspection.ex.InspectionToolWrapper
import com.intellij.codeInspection.ex.Tools
import com.intellij.extapi.psi.PsiFileBase
import com.intellij.lang.Language
import com.intellij.lang.java.JavaLanguage
import com.intellij.openapi.roots.ProjectFileIndex
import com.intellij.openapi.util.io.FileUtil
import com.intellij.psi.PsiFile
import com.intellij.psi.search.scope.packageSet.NamedScope
import com.intellij.psi.search.scope.packageSet.NamedScopeManager
import com.intellij.psi.search.scope.packageSet.PackageSetBase
import com.intellij.testFramework.VfsTestUtil
import com.intellij.testFramework.junit5.TestApplication
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.jetbrains.qodana.license.QodanaLicenseType
import org.jetbrains.qodana.staticAnalysis.QodanaTestFixture.Companion.runTest
import org.jetbrains.qodana.staticAnalysis.inspections.config.DEFAULT_EXCLUDE_SCOPE_MODIFIER
import org.jetbrains.qodana.staticAnalysis.inspections.config.InspectScope
import org.jetbrains.qodana.staticAnalysis.inspections.config.QODANA_EXCLUDE_SCOPE_MODIFIER
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaConfig
import org.jetbrains.qodana.staticAnalysis.inspections.config.QodanaYamlConfig
import org.jetbrains.qodana.staticAnalysis.inspections.runner.startup.LoadedProfile
import org.jetbrains.qodana.staticAnalysis.newProfileWithInspections
import org.jetbrains.qodana.staticAnalysis.profile.MainInspectionGroup
import org.jetbrains.qodana.staticAnalysis.profile.QodanaProfile
import org.jetbrains.qodana.staticAnalysis.qodanaFixture
import org.jetbrains.qodana.staticAnalysis.qodanaProjectFixture
import org.jetbrains.qodana.staticAnalysis.scopes.QodanaAnalysisScope
import org.jetbrains.qodana.util.QodanaMessageReporter
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

@TestApplication
class QodanaInspectionScopesIntegrationTest {
  companion object {
    private val projectFixture = qodanaProjectFixture()
  }

  private val qodana by qodanaFixture(projectFixture)
  private val project get() = qodana.project

  var scopes: Array<NamedScope> = emptyArray()

  lateinit var inspectionContext: QodanaGlobalInspectionContext

  @TempDir
  lateinit var tempDir: Path

  @BeforeEach
  fun setUp() {
    scopes = NamedScopeManager.getInstance(project).scopes
  }

  @AfterEach
  fun tearDown() {
    try {
      if (::inspectionContext.isInitialized) {
        runBlocking {
          inspectionContext.closeQodanaContext()
        }
      }
    }
    finally {
      NamedScopeManager.getInstance(project).scopes = scopes
    }
  }

  @Test
  fun exclude() {
    val excludedInspectionName = "UNUSED_IMPORT"

    val wrappers = provideTest(excludedInspections = mapOf(excludedInspectionName to emptyList())).invoke(dummyPsiFile())

    assertThat(wrappers.map { it.shortName }).doesNotContain(excludedInspectionName)
  }

  @Test
  fun include() {
    val includedInspectionName = "JavaReflectionInvocation"

    val wrappers = provideTest(includedInspections = mapOf(includedInspectionName to emptyList())).invoke(dummyPsiFile())

    assertThat(wrappers.map { it.shortName }).contains(includedInspectionName)
  }

  @Test
  fun `exclude for part of project`() {
    val excludedInspectionName = "UNUSED_IMPORT"
    val excludedPaths = listOf("a", "b")
    val wrappersByFile = provideTest(excludedInspections = mapOf(excludedInspectionName to excludedPaths))

    val wrappersInExcludedPaths = excludedPaths.map { wrappersByFile.invoke(dummyPsiFile(it)) }

    assertThat(wrappersInExcludedPaths[0].map { it.shortName }).doesNotContain(excludedInspectionName)
    assertThat(wrappersInExcludedPaths[1].map { it.shortName }).doesNotContain(excludedInspectionName)
    assertThat(wrappersByFile.invoke(dummyPsiFile("c")).map { it.shortName }).contains(excludedInspectionName)
  }

  @Test
  fun `include for part of project`() {
    val includedInspectionName = "JavaReflectionInvocation"
    val includedPaths = listOf("a", "b")
    val wrappersByFile = provideTest(includedInspections = mapOf(includedInspectionName to includedPaths))

    val wrappersInIncludedPaths = includedPaths.map { wrappersByFile.invoke(dummyPsiFile(it)) }

    assertThat(wrappersInIncludedPaths[0].map { it.shortName }).contains(includedInspectionName)
    assertThat(wrappersInIncludedPaths[1].map { it.shortName }).contains(includedInspectionName)
    assertThat(wrappersByFile.invoke(dummyPsiFile("c")).map { it.shortName }).doesNotContain(includedInspectionName)
  }

  @Test
  fun `exclude for subdirectory`() {
    val excludedInspectionName = "UNUSED_IMPORT"
    val excludedDir = "a"
    val wrappersByFile = provideTest(excludedInspections = mapOf(excludedInspectionName to listOf(excludedDir)))

    val wrappersInExcludedPaths = wrappersByFile.invoke(dummyPsiFile("$excludedDir/b"))

    assertThat(wrappersInExcludedPaths.map { it.shortName }).doesNotContain(excludedInspectionName)
    assertThat(wrappersByFile.invoke(dummyPsiFile("c")).map { it.shortName }).contains(excludedInspectionName)
  }

  @Test
  fun `exclude and include`() {
    val inspectionName = "UNUSED_IMPORT"
    val excludedDir = "a"
    val includedDir = "b"
    val wrappersByFile = provideTest(
      excludedInspections = mapOf(inspectionName to listOf(excludedDir)),
      includedInspections = mapOf(inspectionName to listOf(includedDir)))

    val wrappersInExcludedPaths = wrappersByFile.invoke(dummyPsiFile(excludedDir))
    val wrappersInIncludedPaths = wrappersByFile.invoke(dummyPsiFile(includedDir))

    assertThat(wrappersInExcludedPaths.map { it.shortName }).doesNotContain(inspectionName)
    assertThat(wrappersInIncludedPaths.map { it.shortName }).contains(inspectionName)
  }

  @Test
  fun `include all, exclude a subdirectory`() {
    val inspectionName = "UNUSED_IMPORT"
    val excludedDir = "a"
    val wrappersByFile = provideTest(
      excludedInspections = mapOf(inspectionName to listOf(excludedDir)),
      includedInspections = mapOf(inspectionName to emptyList()))

    val wrappersInExcludedPaths = wrappersByFile.invoke(dummyPsiFile(excludedDir))
    val wrappersInIncludedPaths = wrappersByFile.invoke(dummyPsiFile("b"))

    assertThat(wrappersInExcludedPaths.map { it.shortName }).doesNotContain(inspectionName)
    assertThat(wrappersInIncludedPaths.map { it.shortName }).contains(inspectionName)
  }

  @Test
  fun `exclude two inspections with different paths`() {
    val firstInspectionName = "UNUSED_IMPORT"
    val firstInspectionPath = "a"
    val secondInspectionName = "JavaReflectionInvocation"
    val secondInspectionPath = "b"
    val wrappersByFile = provideTest(
      excludedInspections = mapOf(
        firstInspectionName to listOf(firstInspectionPath),
        secondInspectionName to listOf(secondInspectionPath)))
    val firstWrappers = wrappersByFile.invoke(dummyPsiFile(firstInspectionPath))
    val secondWrappers = wrappersByFile.invoke(dummyPsiFile(secondInspectionPath))

    assertThat(firstWrappers.map { it.shortName }).doesNotContain(firstInspectionName)
    assertThat(firstWrappers.map { it.shortName }).contains(secondInspectionName)

    assertThat(secondWrappers.map { it.shortName }).doesNotContain(secondInspectionName)
    assertThat(secondWrappers.map { it.shortName }).contains(firstInspectionName)
  }

  @Test
  fun `include two inspections with different paths`() {
    val firstInspectionName = "UNUSED_IMPORT"
    val firstInspectionPath = "a"
    val secondInspectionName = "JavaReflectionInvocation"
    val secondInspectionPath = "b"
    val wrappersByFile = provideTest(includedInspections = mapOf(firstInspectionName to listOf(firstInspectionPath),
                                                                 secondInspectionName to listOf(secondInspectionPath)))
    val firstWrappers = wrappersByFile.invoke(dummyPsiFile(firstInspectionPath))
    val secondWrappers = wrappersByFile.invoke(dummyPsiFile(secondInspectionPath))
    val wrappersForThirdPath = wrappersByFile.invoke(dummyPsiFile("c"))

    assertThat(firstWrappers.map { it.shortName }).contains(firstInspectionName)
    assertThat(firstWrappers.map { it.shortName }).doesNotContain(secondInspectionName)

    assertThat(secondWrappers.map { it.shortName }).contains(secondInspectionName)
    assertThat(secondWrappers.map { it.shortName }).doesNotContain(firstInspectionName)


    assertThat(wrappersForThirdPath.map { it.shortName }).doesNotContain(firstInspectionName, secondInspectionName)
  }

  @Test
  fun `exclude All`() {
    val wrappersByFile = provideTest(
      excludedInspections = mapOf("All" to emptyList()),
      inspectionsInProfile = arrayOf("UNUSED_IMPORT", "HardCodedStringLiteral", "JavaReflectionInvocation"))

    val wrappers = wrappersByFile.invoke(dummyPsiFile())

    assertThat(wrappers).isEmpty()
  }

  @Test
  fun `exclude default exclusions`() {
    val inspections = arrayOf("UNUSED_IMPORT", "HardCodedStringLiteral", "JavaReflectionInvocation")
    val wrappersByFile = provideTest(
      excludedInspections = emptyMap(),
      addDefaultExclude = true,
      inspectionsInProfile = inspections)

    val wrappersInExcludedPaths = DEFAULT_EXCLUDE_SCOPE_MODIFIER.scope.paths.associateWith { wrappersByFile(dummyPsiFile(it)) }
    val nonIgnoredWrappers = wrappersByFile(dummyPsiFile())

    wrappersInExcludedPaths.forEach { (path, wrappers) ->
      assertThat(wrappers).describedAs(path).isEmpty()
    }
    assertThat(nonIgnoredWrappers.map { it.shortName }).containsAll(inspections.asList())
  }

  @Test
  fun `exclude qodana output directory`() {
    val inspections = arrayOf("UNUSED_IMPORT", "HardCodedStringLiteral", "JavaReflectionInvocation")
    val wrappersByFile = provideTest(inspectionsInProfile = inspections)

    assertThat(wrappersByFile(dummyPsiFile(".qodana"))).isEmpty()
    assertThat(wrappersByFile(dummyPsiFile()).map { it.shortName }).containsAll(inspections.asList())
  }

  @Test
  fun `exclude edict state directory`() {
    val inspections = arrayOf("UNUSED_IMPORT", "HardCodedStringLiteral", "JavaReflectionInvocation")
    val wrappersByFile = provideTest(inspectionsInProfile = inspections)

    assertThat(wrappersByFile(dummyPsiFile(".edict"))).isEmpty()
    assertThat(wrappersByFile(dummyPsiFile("edict")).map { it.shortName }).containsAll(inspections.asList())
  }

  @Test
  fun `exclude flexinspect scripts of the project inspections directory only`() {
    // `file:` patterns match paths relative to the content root, which is the project root in a real project.
    assertTrue(isEmbeddedExclude("inspections/my-rule.inspection.kts"))
    assertTrue(isEmbeddedExclude("inspections/js/my-rule.inspection.kts"))
    assertFalse(isEmbeddedExclude("inspections/Helper.kt"))
    assertFalse(isEmbeddedExclude("src/inspections/my-rule.inspection.kts"))
    assertFalse(isEmbeddedExclude("build.gradle.kts"))
  }

  private fun provideTest(
    excludedInspections: Map<String, List<String>> = emptyMap(),
    includedInspections: Map<String, List<String>> = emptyMap(),
    addDefaultExclude: Boolean = false,
    inspectionsInProfile: Array<String> = excludedInspections.keys.toTypedArray(),
  ): (PsiFile) -> List<InspectionToolWrapper<*, *>> {
    lateinit var ret: (PsiFile) -> List<InspectionToolWrapper<*, *>>

    runTest {
      val profile = newProfileWithInspections(*inspectionsInProfile)
      val outputPath = getTempOutputPath()

      val qodanaConfig = QodanaConfig.fromYaml(
        projectPath = Path.of(qodana.sourceRoot.path),
        outPath = outputPath,
        yaml = QodanaYamlConfig.EMPTY_V1.copy(
          exclude = excludedInspections.map { InspectScope(it.key, it.value) },
          include = includedInspections.map { InspectScope(it.key, it.value) },
        ),
        includeAbsent = false,
      )

      val scope = QodanaAnalysisScope.fromConfigOrDefault(qodanaConfig, project) {
        error("Could not find configured project scope at path $it")
      }

      val qodanaProfile = QodanaProfile(MainInspectionGroup(profile).applyConfig(qodanaConfig, project, addDefaultExclude), emptyList(),
                                        project,
                                        QodanaLicenseType.ULTIMATE_PLUS)
      val runContext = QodanaRunContext(
        project,
        LoadedProfile(profile, "", ""),
        scope,
        qodanaProfile,
        qodanaConfig,
        this,
        QodanaMessageReporter.DEFAULT
      )
      inspectionContext = runContext.createGlobalInspectionContext(outputPath, qodanaProfile)
      val includeDoNotShow = inspectionContext.effectiveProfile.singleTool != null

      ret = { file: PsiFile ->
        val tools = initializeTools(inspectionContext)
        inspectionContext.getWrappersFromTools(tools, file, includeDoNotShow)
      }

    }

    return ret
  }

  private fun dummyPsiFile(relativePath: String = "", language: Language = JavaLanguage.INSTANCE): PsiFile {
    val extension = language.associatedFileType?.defaultExtension ?: "unknown"
    val className = if (relativePath.isNotBlank()) "Name-$relativePath" else "Name"
    val filename = "$relativePath/$className.$extension"
    val virtualFile = VfsTestUtil.createFile(qodana.sourceRoot, filename, "class $className{}")

    return object : PsiFileBase(qodana.psiManager.findViewProvider(virtualFile)!!, language) {
      override fun getVirtualFile() = virtualFile
      override fun getFileType() = virtualFile.fileType
    }
  }

  /** Whether the always-applied exclusion covers a file at [relativePath] of the content root. */
  private fun isEmbeddedExclude(relativePath: String): Boolean {
    val contentRoot = ProjectFileIndex.getInstance(project).getContentRootForFile(qodana.sourceRoot)!!
    val file = VfsTestUtil.createFile(contentRoot, relativePath, "")
    val scope = QODANA_EXCLUDE_SCOPE_MODIFIER.scope.getProfileScope(Path.of(qodana.sourceRoot.path)) as PackageSetBase
    return scope.contains(file, project, null)
  }

  private fun initializeTools(context: QodanaGlobalInspectionContext): MutableList<Tools> {
    val localSimpleTools = mutableListOf<Tools>()
    val globalSimpleTools = mutableListOf<Tools>()
    context.initializeTools(mutableListOf(), localSimpleTools, globalSimpleTools)
    return (globalSimpleTools + localSimpleTools).toMutableList()
  }

  private fun getTempOutputPath(): Path {
    return FileUtil.createTempDirectory(tempDir.toFile(), qodana.testName, null, true).toPath()
  }
}
