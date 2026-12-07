package com.intellij.protobuf.lang.imspection

import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.protobuf.ide.settings.PbProjectSettings
import com.intellij.protobuf.lang.inspection.PbDuplicatedImportsInspection
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@TestApplication
class PbDuplicatedImportsInspectionTest {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)
  private val tempDirUrl: String get() = myFixture.tempDirFixture.getFile("")!!.url

  @BeforeEach
  fun setUp() {
    myFixture.enableInspections(PbDuplicatedImportsInspection::class.java)
  }

  @AfterEach
  fun afterEachTest() {
    PbProjectSettings.getInstance(myFixture.project).importPathEntries = mutableListOf()
      //PbImportPathsConfiguration.getInstance(myFixture.project).getBuiltInIncludeEntry())
  }

  @Test
  fun `test several imports with the same text`(): Unit = timeoutRunBlocking {
    PbProjectSettings.getInstance(myFixture.project).importPathEntries.add(PbProjectSettings.ImportPathEntry("$tempDirUrl/directory", ""))
    myFixture.addFileToProject("/directory/importMe.proto", """
      syntax = "proto3";
      message ImportedMessage {}
    """.trimIndent())

    myFixture.configureByText("main.proto", """
      syntax = "proto3";

      import <error descr="Duplicated import statements">"directory/importMe.proto"</error>;
      import <error descr="Duplicated import statements">"directory/importMe.proto"</error>;

      message MainMessage {}
    """.trimIndent())
    myFixture.checkHighlighting(true, true, true)
  }

  @Test
  fun `test effectively equal imports detection`(): Unit = timeoutRunBlocking {
    PbProjectSettings.getInstance(myFixture.project).importPathEntries.apply {
      add(PbProjectSettings.ImportPathEntry("$tempDirUrl/root", ""))
      add(PbProjectSettings.ImportPathEntry("$tempDirUrl/root/directory", ""))
    }

    myFixture.addFileToProject("/root/directory/importMe.proto", """
      syntax = "proto3";
      message ImportedMessage {}
    """.trimIndent())

    myFixture.configureByText("main.proto", """
      syntax = "proto3";
      
      import <error descr="Duplicated import statements">"importMe.proto"</error>;
      import <error descr="Duplicated import statements">"directory/importMe.proto"</error>;
            
      message MainMessage {}
    """.trimIndent())
    myFixture.checkHighlighting(true, true, true)
  }

  @Test
  fun `test import without duplicates not affected`(): Unit = timeoutRunBlocking {
    PbProjectSettings.getInstance(myFixture.project).importPathEntries.apply {
      add(PbProjectSettings.ImportPathEntry("$tempDirUrl/directory1", ""))
      add(PbProjectSettings.ImportPathEntry("$tempDirUrl/directory2", ""))
    }
    myFixture.addFileToProject("/directory1/importMe1.proto", """
      syntax = "proto3";
      message ImportedMessage1 {}
    """.trimIndent())
    myFixture.addFileToProject("/directory2/importMe2.proto", """
      syntax = "proto3";
      message ImportedMessage2 {}
    """.trimIndent())

    myFixture.configureByText("main.proto", """
      syntax = "proto3";

      import <error descr="Duplicated import statements">"importMe1.proto"</error>;
      import "importMe2.proto";
      import <error descr="Duplicated import statements">"importMe1.proto"</error>;

      message MainMessage {}
    """.trimIndent())
    myFixture.checkHighlighting(true, true, true)
  }
}