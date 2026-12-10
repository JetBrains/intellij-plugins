package org.jetbrains.qodana.yaml

import com.intellij.codeInsight.lookup.Lookup
import com.intellij.codeInspection.ex.InspectionProfileImpl
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.EDT
import com.intellij.openapi.observable.util.whenDisposed
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.RegistryKey
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.TestDisposable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@TestApplication
class QodanaYamlTest {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)

  @TestDisposable
  lateinit var testRootDisposable: Disposable

  @BeforeEach
  fun setUp() {
    val initInspections = InspectionProfileImpl.INIT_INSPECTIONS

    InspectionProfileImpl.INIT_INSPECTIONS = true
    testRootDisposable.whenDisposed {
      InspectionProfileImpl.INIT_INSPECTIONS = initInspections
    }
  }

  @Test
  fun `test inspection completion offers All option`(): Unit = timeoutRunBlocking {
    setupYamlSample("""
      include:
        - name: Al<caret>
    """.trimIndent())
    myFixture.completeBasic()
    withContext(Dispatchers.EDT) {
      myFixture.type(Lookup.REPLACE_SELECT_CHAR)
    }

    myFixture.checkResult(
      """
      include:
        - name: All
      """.trimIndent()
    )
  }

  @Test
  @RegistryKey(key = "ide.completion.variant.limit", value = "10000")
  fun `test inspection completion lots of options for include`() {
    setupYamlSample("""
      include:
        - name: <caret>
    """.trimIndent())

    checkCompletionVariantsContain("All", "Sanity1", "StartFromMeOne", "Recommended0") { completions ->
      assert(completions.size > 55) { "Expected a lot (>500) of inspections" }
    }
  }

  fun `ignore_test inspection completion only All and included for exclude (empty profile)`() {
    setupYamlSample("""
      profile:
        name: test.empty
      include:
        - name: StartFromMeTwo
      exclude:
        - name: <caret>
    """.trimIndent())

    checkCompletionVariantsContain("All", "StartFromMeTwo") { completions ->
      assertEquals(2, completions.size)
    }
  }

  fun `ignore_test inspection completion offers (All + included + inspections from profile) for exclude (sanity profile)`() {
    setupYamlSample("""
      profile:
        name : test.qodana.sanity
      include:
        - name: Recommended15
      exclude:
        - name: <caret>
    """.trimIndent())

    checkCompletionVariantsEqual(
      "All", "Recommended15",
      "Sanity1", "Sanity2", "Sanity3", "Sanity4", "Sanity5"
    )
  }

  fun `ignore_ test inspection completion offers inspections from profile for exclude (recommended profile)`() {
    setupYamlSample("""
      profile:
        name : test.qodana.recommended
      exclude:
        - name: <caret>
    """.trimIndent())

    checkCompletionVariantsContain(
      // Contains all
      "All",
      // Contains all from sanity
      *PROFILE_SANITY.inspections.map { it.shortName }.toTypedArray(),
      // Contains all from starter
      *PROFILE_STARTER.inspections.map { it.shortName }.toTypedArray(),
      // Contains something else (more rare inspections)
      "Recommended14"
    ) { completions ->
      // A lot of them
      assert(completions.size > 55)
    }
  }

  @Test
  fun `test profile completion`() {
    setupYamlSample("""
      profile:
        - name : <caret>
    """.trimIndent(), withMockProfiles = false)

    checkCompletionVariantsContain("empty", "Default", "qodana.starter", "qodana.recommended")
  }

  @Test
  fun `test inspection completion for profile group inspections`() {
    setupYamlSample("""
      profile:
        groups:
          - groupId: MyGroup
            inspections:
              - Sanity<caret>
    """.trimIndent())

    checkCompletionVariantsContain("Sanity1", "Sanity2", "Sanity3", "Sanity4", "Sanity5")
  }

  @Test
  fun `test inspection completion for profile inspections`() {
    setupYamlSample("""
      profile:
        inspections:
          - inspection: Sanity<caret>
            enabled: true
    """.trimIndent())

    checkCompletionVariantsContain("Sanity1", "Sanity2", "Sanity3", "Sanity4", "Sanity5")
  }

  @Test
  fun `test group completion for profile inspections`() {
    setupYamlSample("""
      profile:
        groups:
          - groupId: MyGroup
            inspections:
              - Sanity1
        inspections:
          - group: <caret>
            enabled: true
    """.trimIndent())

    checkCompletionVariantsContain("ALL", "GLOBAL", "LOCAL", "MyGroup", "category:Group", "category:Group/Sanity", "category:Kotlin/Start")
  }

  @Test
  fun `test group completion for profile group groups`() {
    setupYamlSample("""
      profile:
        groups:
          - groupId: MyGroup
            groups:
              - <caret>
    """.trimIndent())

    checkCompletionVariantsContain("ALL", "MyGroup", "category:Java", "category:Java/Start")
  }

  @Test
  fun `test category completion inserts the value in quotes`() {
    setupYamlSample("""
      profile:
        inspections:
          - group: category:Kotlin/S<caret>
    """.trimIndent())
    myFixture.completeBasic()

    myFixture.checkResult(
      """
      profile:
        inspections:
          - group: "category:Kotlin/Start"<caret>
      """.trimIndent()
    )
  }

  @Test
  fun `test category completion keeps the quotes of a quoted value`() {
    setupYamlSample("""
      profile:
        groups:
          - groupId: MyGroup
            groups:
              - 'category:Kotlin/S<caret>'
    """.trimIndent())
    myFixture.completeBasic()

    myFixture.checkResult(
      """
      profile:
        groups:
          - groupId: MyGroup
            groups:
              - 'category:Kotlin/Start<caret>'
      """.trimIndent()
    )
  }

  @Test
  fun `test path completion`() {
    myFixture.createFile("file1.kt", "")
    myFixture.createFile("file2.kt", "")

    setupYamlSample("""
      include:
        - name : All
          paths:
            - <caret>
    """.trimIndent())

    checkCompletionVariantsContain("qodana.yaml", "file1.kt", "file2.kt")
  }

  private fun setupYamlSample(code: String, withMockProfiles: Boolean = true) {
    myFixture.configureByText("qodana.yaml", code)
    myFixture.allowTreeAccessForAllFiles()
    if (withMockProfiles) {
      setupMockProfiles(myFixture.project, testRootDisposable)
    }
  }

  private fun checkCompletionVariantsContain(vararg expected: String, extraChecks: (List<String>) -> Unit = {}) {
    val variants = myFixture.completeBasic()
    val actual = variants.flatMap { it.allLookupStrings }.distinct().sorted()
    assertEquals(expected.toList().sorted().distinct(), actual.filter { it in expected })
    extraChecks(actual)
  }

  private fun checkCompletionVariantsEqual(vararg expected: String, extraChecks: (List<String>) -> Unit = {}) {
    val variants = myFixture.completeBasic()
    val actual = variants.flatMap { it.allLookupStrings }.distinct().sorted()
    assertEquals(expected.toList().sorted(), actual)
    extraChecks(actual)
  }
}