// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.deprecated

import com.intellij.openapi.application.readAction
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.RegistryKey
import com.intellij.testFramework.junit5.TestApplication
import org.angular2.Angular2TestUtil
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@Deprecated("Use test appropriate for IDE feature being tested - e.g. completion/resolve/highlighting ")
@TestApplication
@RegistryKey(key = "ast.loading.filter", value = "true")
class Angular2ScopesTest {
  private val projectFixture = codeInsightProjectFixture()
  private val myFixture by codeInsightFixture(projectFixture)

  @BeforeEach
  fun setUp() {
    myFixture.testDataPath = getTestDataPath()
  }

  private fun getTestDataPath(): String {
    return Angular2TestUtil.getBaseTestDataPath() + "deprecated/scopes"
  }

  @Test
  fun testReferencesAndVariablesScopes(): Unit = timeoutRunBlocking {
    myFixture.configureByFiles("refsAndVars.html", "refsAndVars.ts", "package.json")
    val fileText = myFixture.getFile().getText()
    val TEST_PREFIX = "resolveRef-"
    var lastCase = 0
    var i = 0
    var offset: Int
    while (fileText.indexOf(TEST_PREFIX, lastCase).also { offset = it } > 0) {
      i++
      lastCase = offset + 8
      val result = fileText[offset + TEST_PREFIX.length]
      val testCase = "test case " + i + " (`" + fileText.substring(offset, fileText.indexOf("}", offset) + 2) + "`)"
      assert(result == 'T' || result == 'F') { "Bad result spec for $testCase: $result" }
      val ref = readAction { myFixture.getFile().findReferenceAt(offset + TEST_PREFIX.length + 6) }
      assertNotNull(ref, "Ref is empty for $testCase")
      val resolve = readAction { ref!!.resolve() }
      assertEquals(result == 'T', resolve != null, "Bad result for $testCase")
    }
  }
}
