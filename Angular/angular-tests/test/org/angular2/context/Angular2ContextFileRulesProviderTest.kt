// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.context

import com.intellij.openapi.application.readAction
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.polySymbols.context.PolyContext
import com.intellij.polySymbols.context.impl.PolyContextFileVocabulary
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Checks the declarations of the Angular context kinds that only a `.jb-context` file sets.
 */
@TestApplication
class Angular2ContextFileRulesProviderTest {
  private val projectFixture = codeInsightProjectFixture()
  private val myFixture by codeInsightFixture(projectFixture)

  @Test
  fun `the vocabulary of a context file has the Angular kinds`(): Unit = timeoutRunBlocking {
    val directory = myFixture.addFileToProject("index.html", "").virtualFile.parent
    val names = readAction { PolyContextFileVocabulary.create(myFixture.project, directory).names }
    assertEquals(setOf("true", "false"), names["angular-service-support"])
    assertTrue("V_19_2" in names.getValue("angular-version"))
    assertTrue("V_2_NO_EXPANSION_FORMS" in names.getValue("angular-template-syntax"))
    assertTrue("angular" in names.getValue("framework"))
    assertTrue(names.getValue("html-template-language").containsAll(setOf("html", "angular")))
  }

  @Test
  fun `a project without a context file has no value of the kinds`(): Unit = timeoutRunBlocking {
    myFixture.addFileToProject("package.json", """{ "dependencies": { "@angular/core": "19.2.0" } }""")
    val file = myFixture.addFileToProject("index.html", "").virtualFile
    for (kind in listOf("angular-version", "angular-template-syntax", "angular-service-support", "html-template-language")) {
      assertNull(readAction { PolyContext.get(kind, file, myFixture.project) }, kind)
    }
  }
}
