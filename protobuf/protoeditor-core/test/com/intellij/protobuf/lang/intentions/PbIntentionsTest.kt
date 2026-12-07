package com.intellij.protobuf.lang.intentions

import com.intellij.openapi.application.EDT
import com.intellij.openapi.command.undo.UndoManager
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.protobuf.ide.settings.PbProjectSettings
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.fixtures.CodeInsightTestFixture
import com.intellij.testFramework.junit5.TestApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@TestApplication
internal class PbIntentionsTest {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)
  private val tempDirUrl: String get() = myFixture.tempDirFixture.getFile("")!!.url

  @BeforeEach
  fun beforeEachTest() {
    PbProjectSettings.getInstance(myFixture.project).apply {
      importPathEntries = mutableListOf()
      isIndexBasedResolveEnabled = false
    }
  }

  @AfterEach
  fun afterEachTest() {
    PbProjectSettings.getInstance(myFixture.project).importPathEntries = mutableListOf()
  }

  @Test
  fun `configure plugin from import statement`(): Unit = timeoutRunBlocking {
    myFixture.addFileToProject("/directory/importMe.proto", """
      message ImportedMessage {}
    """.trimIndent())
    myFixture.configureByText("main.proto", """
      syntax = "proto3";
      
      import "<error descr="Cannot resolve import 'importMe.proto'">importMe.proto</error>";
      
      message MainMessage {
        <error descr="Cannot resolve symbol 'ImportedMessage'"><error descr="Message, enum, or built-in type expected">ImportedMessage</error></error> importedMessageField = 1;
      }
    """.trimIndent())

    myFixture.checkHighlighting(true, true, true)
    withContext(Dispatchers.EDT) {
      myFixture.editor.caretModel.moveToOffset(myFixture.file.text.indexOf("importMe.proto"))
    }
    val availableIntentions = myFixture.availableIntentions
    withContext(Dispatchers.EDT) {
      availableIntentions.firstOrNull { it.text == "Add import path to plugin settings" }!!.invoke(
        myFixture.project, myFixture.editor, myFixture.file
      )
    }

    assertTrue(
      PbProjectSettings.getInstance(myFixture.project)
        .importPathEntries
        .contains(PbProjectSettings.ImportPathEntry("$tempDirUrl/directory", ""))
    )

    // should be no errors both in import statement and among imported entities
    myFixture.checkResult("""
      syntax = "proto3";
      
      import "importMe.proto";
      
      message MainMessage {
        ImportedMessage importedMessageField = 1;
      }
    """.trimIndent())
  }

  @Test
  fun `add import statement and configure plugin`(): Unit = timeoutRunBlocking {
    myFixture.addFileToProject("/imports/importMe.proto", """
      message ImportedMessage {}
    """.trimIndent())
    configureAndCheckHighlighting(myFixture, "main.proto", """
      syntax = "proto3";
      
      import "<error descr="Cannot resolve import 'unknown.proto'">unknown.proto</error>";
            
      message MainMessage {
        <error descr="Cannot resolve symbol 'ImportedMessage'"><error descr="Message, enum, or built-in type expected">Imported<caret>Message</error></error> importedMessageField = 1;
      }
    """.trimIndent())

    findAndInvokeIntention(myFixture)

    configureAndCheckHighlighting(myFixture, "main.proto", """
      syntax = "proto3";
      
      import "<error descr="Cannot resolve import 'unknown.proto'">unknown.proto</error>";
      import "importMe.proto";
      
      message MainMessage {
        ImportedMessage importedMessageField = 1;
      }
    """.trimIndent())

    assertTrue(
      PbProjectSettings.getInstance(myFixture.project)
        .importPathEntries
        .contains(PbProjectSettings.ImportPathEntry("$tempDirUrl/imports", ""))
    )
  }

  @Test
  fun `find existing import statement and configure plugin`(): Unit = timeoutRunBlocking {
    myFixture.addFileToProject("/imports/importMe.proto", """
      message ImportedMessage {}
    """.trimIndent())
    configureAndCheckHighlighting(myFixture, "main.proto", """
      syntax = "proto3";
      
      import "<error descr="Cannot resolve import 'unknown.proto'">unknown.proto</error>";
      import "<error descr="Cannot resolve import 'importMe.proto'">importMe.proto</error>";
            
      message MainMessage {
        <error descr="Cannot resolve symbol 'ImportedMessage'"><error descr="Message, enum, or built-in type expected">Imported<caret>Message</error></error> importedMessageField = 1;
      }
    """.trimIndent())

    assertFalse(
      PbProjectSettings.getInstance(myFixture.project)
        .importPathEntries
        .contains(PbProjectSettings.ImportPathEntry("$tempDirUrl/imports", ""))
    )

    findAndInvokeIntention(myFixture)
    configureAndCheckHighlighting(myFixture, "main.proto", """
      syntax = "proto3";
      
      import "<error descr="Cannot resolve import 'unknown.proto'">unknown.proto</error>";
      import "importMe.proto";
            
      message MainMessage {
        ImportedMessage importedMessageField = 1;
      }
    """.trimIndent())
    assertTrue(
      PbProjectSettings.getInstance(myFixture.project)
        .importPathEntries
        .contains(PbProjectSettings.ImportPathEntry("$tempDirUrl/imports", ""))
    )
  }

  @Test
  fun `configure settings with respect to existing unresolved import statement`(): Unit = timeoutRunBlocking {
    myFixture.addFileToProject("/root/imports/importMe.proto", """
      message ImportedMessage {}
    """.trimIndent())
    configureAndCheckHighlighting(myFixture, "main.proto", """
      syntax = "proto3";
      
      import "<error descr="Cannot resolve import 'unknown.proto'">unknown.proto</error>";
      import "<error descr="Cannot resolve import 'imports/importMe.proto'">imports/importMe.proto</error>";
            
      message MainMessage {
        <error descr="Cannot resolve symbol 'ImportedMessage'"><error descr="Message, enum, or built-in type expected">Imported<caret>Message</error></error> importedMessageField = 1;
      }
    """.trimIndent())

    assertFalse(
      PbProjectSettings.getInstance(myFixture.project)
        .importPathEntries
        .contains(PbProjectSettings.ImportPathEntry("$tempDirUrl/root", ""))
    )

    findAndInvokeIntention(myFixture)
    configureAndCheckHighlighting(myFixture, "main.proto", """
      syntax = "proto3";
      
      import "<error descr="Cannot resolve import 'unknown.proto'">unknown.proto</error>";
      import "imports/importMe.proto";
            
      message MainMessage {
        ImportedMessage importedMessageField = 1;
      }
    """.trimIndent())
    assertTrue(
      PbProjectSettings.getInstance(myFixture.project)
        .importPathEntries
        .contains(PbProjectSettings.ImportPathEntry("$tempDirUrl/root", ""))
    )
  }

  @Test
  fun `no intention for non-existent fqn`(): Unit = timeoutRunBlocking {
    myFixture.configureByText("main.proto", """
      syntax = "proto3";
                  
      message MainMessage {
        <error descr="Cannot resolve symbol 'UnknownMessage'"><error descr="Message, enum, or built-in type expected">Unknown<caret>Message</error></error> importedMessageField = 1;
      }
    """.trimIndent())

    myFixture.checkHighlighting(true, true, true)
    assertNull(myFixture.getAvailableIntention("Add import statement and configure import path"))
  }

  @Test
  fun `add import statement to empty imports list`(): Unit = timeoutRunBlocking {
    myFixture.addFileToProject("/imports/importMe.proto", """
      message ImportedMessage {}
    """.trimIndent())

    myFixture.configureByText("main.proto", """
      syntax = "proto3";
                  
      message MainMessage {
        <error descr="Cannot resolve symbol 'ImportedMessage'"><error descr="Message, enum, or built-in type expected">Imported<caret>Message</error></error> importedMessageField = 1;
      }
    """.trimIndent())
    myFixture.checkHighlighting(true, true, true)

    findAndInvokeIntention(myFixture)

    myFixture.checkResult("""
      syntax = "proto3";
      import "importMe.proto";
      
      message MainMessage {
        ImportedMessage importedMessageField = 1;
      }
    """.trimIndent())

    assertTrue(
      PbProjectSettings.getInstance(myFixture.project)
        .importPathEntries
        .contains(PbProjectSettings.ImportPathEntry("$tempDirUrl/imports", ""))
    )
  }

  @Test
  fun `add import statement to file without required header`(): Unit = timeoutRunBlocking {
    myFixture.addFileToProject("/imports/importMe.proto", """
      message ImportedMessage {}
    """.trimIndent())

    myFixture.configureByText("main.proto", """
      message MainMessage {
        <error descr="Fields must have labels in proto2 (optional, required, or repeated)"><error descr="Cannot resolve symbol 'ImportedMessage'"><error descr="Message, enum, or built-in type expected">Imported<caret>Message</error></error> importedMessageField = 1;</error>
      }
    """.trimIndent())
    myFixture.checkHighlighting(true, true, true)

    findAndInvokeIntention(myFixture)

    myFixture.checkResult("""
      import "importMe.proto";
      message MainMessage {
        ImportedMessage importedMessageField = 1;
      }
    """.trimIndent())

    assertTrue(
      PbProjectSettings.getInstance(myFixture.project)
        .importPathEntries
        .contains(PbProjectSettings.ImportPathEntry("$tempDirUrl/imports", ""))
    )
  }

  @Test
  fun `resolve ambiguous import, add statement and configure settings`(): Unit = timeoutRunBlocking {
    myFixture.addFileToProject("/imports1/importMe1.proto", """
      message ImportedMessage {}
    """.trimIndent())
    myFixture.addFileToProject("/imports2/importMe2.proto", """
      message ImportedMessage {}
    """.trimIndent())

    myFixture.configureByText("main.proto", """
      message MainMessage {
        <error descr="Fields must have labels in proto2 (optional, required, or repeated)"><error descr="Cannot resolve symbol 'ImportedMessage'"><error descr="Message, enum, or built-in type expected">Imported<caret>Message</error></error> importedMessageField = 1;</error>
      }
    """.trimIndent())
    myFixture.checkHighlighting(true, true, true)

    findAndInvokeIntention(myFixture)

    myFixture.checkResult("""
      import "importMe1.proto";
      message MainMessage {
        ImportedMessage importedMessageField = 1;
      }
    """.trimIndent())
    assertTrue(
      PbProjectSettings.getInstance(myFixture.project)
        .importPathEntries
        .contains(PbProjectSettings.ImportPathEntry("$tempDirUrl/imports1", ""))
    )
  }

  @Test
  fun `find and fix one of several suitable import statements`(): Unit = timeoutRunBlocking {
    myFixture.addFileToProject("/root1/imports1/importMe1.proto", """
      message ImportedMessage {}
    """.trimIndent())
    myFixture.addFileToProject("/aaa/root2/imports2/importMe2.proto", """
      message ImportedMessage {}
    """.trimIndent())

    myFixture.configureByText("main.proto", """
      import "<error descr="Cannot resolve import 'imports1/importMe1.proto'">imports1/importMe1.proto</error>";
      import "<error descr="Cannot resolve import 'aaa/imports2/importMe2.proto'">aaa/imports2/importMe2.proto</error>";

      message MainMessage {
        <error descr="Fields must have labels in proto2 (optional, required, or repeated)"><error descr="Cannot resolve symbol 'ImportedMessage'"><error descr="Message, enum, or built-in type expected">Imported<caret>Message</error></error> importedMessageField = 1;</error>
      }
    """.trimIndent())
    myFixture.checkHighlighting(true, true, true)
    findAndInvokeIntention(myFixture)

    assertTrue(
      PbProjectSettings.getInstance(myFixture.project)
        .importPathEntries
        .contains(PbProjectSettings.ImportPathEntry("$tempDirUrl/root1", ""))
    )
  }

  @Test
  fun `plugin settings and PSI structure are undone via single undo call`(): Unit = timeoutRunBlocking {
    myFixture.addFileToProject("/imports/importMe.proto", """
      message ImportedMessage {}
    """.trimIndent())

    configureAndCheckHighlighting(myFixture, "main.proto", """
      syntax = "proto3";
                  
      message MainMessage {
        <error descr="Cannot resolve symbol 'ImportedMessage'"><error descr="Message, enum, or built-in type expected">Imported<caret>Message</error></error> importedMessageField = 1;
      }
    """.trimIndent())

    findAndInvokeIntention(myFixture)

    myFixture.checkResult("""
      syntax = "proto3";
      import "importMe.proto";
      
      message MainMessage {
        ImportedMessage importedMessageField = 1;
      }
    """.trimIndent())
    assertTrue(
      PbProjectSettings.getInstance(myFixture.project)
        .importPathEntries
        .contains(PbProjectSettings.ImportPathEntry("$tempDirUrl/imports", ""))
    )

    withContext(Dispatchers.EDT) {
      val selectedEditor = FileEditorManager.getInstance(myFixture.project).getSelectedEditor(myFixture.file.virtualFile)
      UndoManager.getInstance(myFixture.project).undo(selectedEditor)
    }
    @Suppress("SameParameterValue")
    configureAndCheckHighlighting(myFixture, "main.proto", """
      syntax = "proto3";
                  
      message MainMessage {
        <error descr="Cannot resolve symbol 'ImportedMessage'"><error descr="Message, enum, or built-in type expected">ImportedMessage</error></error> importedMessageField = 1;
      }
    """.trimIndent())
    assertFalse(
      PbProjectSettings.getInstance(myFixture.project)
        .importPathEntries
        .contains(PbProjectSettings.ImportPathEntry("$tempDirUrl/imports", ""))
    )
  }

  private suspend fun findAndInvokeIntention(fixture: CodeInsightTestFixture) {
    val intention = fixture.getAvailableIntention("Add import statement and configure import path")
    assertNotNull(intention, "intentions: "+fixture.availableIntentions)
    withContext(Dispatchers.EDT) {
      intention!!.invoke(fixture.project, fixture.editor, fixture.file)
    }
  }

  @Suppress("SameParameterValue")
  private fun configureAndCheckHighlighting(fixture: CodeInsightTestFixture, fileName: String, text: String) {
    fixture.configureByText(fileName, text)
    fixture.checkHighlighting(true, true, true)
  }
}