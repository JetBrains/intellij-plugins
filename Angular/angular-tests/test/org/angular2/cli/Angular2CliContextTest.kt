// Copyright 2000-2020 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.angular2.cli

import com.intellij.codeInsight.daemon.impl.analysis.HtmlUnknownTargetInspection
import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.WriteAction
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.polySymbols.testFramework.moveToOffsetBySignature
import com.intellij.psi.css.inspections.invalid.CssUnknownTargetInspection
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.angular2.Angular2TestUtil
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@TestApplication
class Angular2CliContextTest {
  companion object {
  }

  private val projectFixture = codeInsightProjectFixture()

  private val myFixture by codeInsightFixture(projectFixture)

  @BeforeEach
  fun setUp() {
    myFixture.testDataPath = getTestDataPath()
  }

  private fun getTestDataPath(): String {
    return Angular2TestUtil.getBaseTestDataPath() + "cli/context"
  }

  @Test
  fun testAngular9(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(HtmlUnknownTargetInspection::class.java)
    myFixture.copyDirectoryToProject("angular-9", ".")
    myFixture.configureFromTempProjectFile("src/app/app.component.html")
    myFixture.checkHighlighting(true, false, true)
    WriteAction.runAndWait<RuntimeException> {
      myFixture.getEditor().getDocument().setText("<img src=''/>")
      FileDocumentManager.getInstance().saveAllDocuments()
    }
    withContext(Dispatchers.EDT) { myFixture.moveToOffsetBySignature("<img src='<caret>'/>") }
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("favicon.ico", "image.png")
  }

  @Test
  fun testAngular9Css(): Unit = timeoutRunBlocking {
    myFixture.enableInspections(CssUnknownTargetInspection::class.java)
    myFixture.copyDirectoryToProject("angular-9", ".")
    myFixture.configureFromTempProjectFile("src/app/app.component.css")
    myFixture.checkHighlighting(true, false, true)
    WriteAction.runAndWait<RuntimeException> {
      myFixture.getEditor().getDocument().setText("div {\nbackground-image=url('')\n}")
      FileDocumentManager.getInstance().saveAllDocuments()
    }
    withContext(Dispatchers.EDT) { myFixture.moveToOffsetBySignature("url('<caret>')") }
    myFixture.completeBasic()
    assertThat(myFixture.getLookupElementStrings()!!).contains("favicon.ico", "image.png")
  }
}
