package com.intellij.protobuf.lang.refactor

import com.intellij.codeInsight.actions.OptimizeImportsAction
import com.intellij.ide.DataManager
import com.intellij.openapi.application.EDT
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.protobuf.ide.settings.PbProjectSettings
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test

@TestApplication
internal class PbOptimizeImportsTest {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)
  private val tempDirUrl: String get() = myFixture.tempDirFixture.getFile("")!!.url

  @AfterEach
  fun afterEachTest() {
    PbProjectSettings.getInstance(myFixture.project).importPathEntries = mutableListOf()
  }

  @Test
  fun `test duplicate import`(): Unit = timeoutRunBlocking {
    PbProjectSettings.getInstance(myFixture.project).importPathEntries.add(PbProjectSettings.ImportPathEntry("$tempDirUrl/directory", ""))
    myFixture.addFileToProject("/directory/importMe.proto", """
      syntax = "proto3";
      message ImportedMessage {}
    """.trimIndent())

    myFixture.configureByText("main.proto", """
      syntax = "proto3";
      
      import "directory/import<caret>Me.proto";
      import "directory/importMe.proto";
      
      message MainMessage {}
    """.trimIndent())
    myFixture.checkHighlighting(true, true, true)
    withContext(Dispatchers.EDT) {
      OptimizeImportsAction.actionPerformedImpl(DataManager.getInstance().getDataContext(myFixture.editor.contentComponent))
      FileDocumentManager.getInstance().saveAllDocuments()
    }

    myFixture.checkResult("""
      syntax = "proto3";
      
      import "directory/importMe.proto";
      
      message MainMessage {}
    """.trimIndent())
  }

  @Test
  fun `test implicit duplicate import`(): Unit = timeoutRunBlocking {
    PbProjectSettings.getInstance(myFixture.project).importPathEntries.add(PbProjectSettings.ImportPathEntry("$tempDirUrl/root", ""))
    PbProjectSettings.getInstance(myFixture.project).importPathEntries.add(PbProjectSettings.ImportPathEntry("$tempDirUrl/root/directory", ""))
    myFixture.addFileToProject("/root/directory/importMe.proto", """
      syntax = "proto3";
      message ImportedMessage {}
    """.trimIndent())

    myFixture.configureByText("main.proto", """
      syntax = "proto3";
      
      import "import<caret>Me.proto";
      import "directory/importMe.proto";
            
      message MainMessage {}
    """.trimIndent())
    myFixture.checkHighlighting(true, true, true)
    withContext(Dispatchers.EDT) {
      OptimizeImportsAction.actionPerformedImpl(DataManager.getInstance().getDataContext(myFixture.editor.contentComponent))
      FileDocumentManager.getInstance().saveAllDocuments()
    }

    myFixture.checkResult("""
      syntax = "proto3";
      
      import "importMe.proto";
      
      message MainMessage {}
    """.trimIndent())
  }
}