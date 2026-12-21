package org.jetbrains.astro.codeInsight

import com.intellij.codeInsight.editorActions.XmlTagNameSynchronizer
import com.intellij.openapi.application.WriteAction
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.psi.PsiDocumentManager
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.runInEdtAndWait
import com.intellij.util.ref.GCUtil
import org.jetbrains.astro.AstroFixture
import org.jetbrains.astro.astroFixture
import org.junit.jupiter.api.Test

@TestApplication
class AstroReloadFromDiskTest {

  private val astro: AstroFixture by astroFixture("codeInsight/commenter")

  /**
   * Without the AST in memory, a PSI access before the document change reads the stubs of the new file text.
   */
  @Test
  fun testReloadWithUnloadedAst() {
    val fixture = astro.fixture
    val newText = "---\nconst a = 1\nconst b = 2\n---\n<div></div>\n<p></p>\n"
    runInEdtAndWait {
      fixture.configureByText("reload.astro", "---\nconst a = 1\n---\n<div></div>\n")
      XmlTagNameSynchronizer.getInstance(fixture.project).waitForSynchronizersCreation()
      // The change drops the cached `XmlExtension` of the file.
      fixture.type(" ")
      PsiDocumentManager.getInstance(fixture.project).commitAllDocuments()
      FileDocumentManager.getInstance().saveAllDocuments()
    }
    GCUtil.tryGcSoftlyReachableObjects()
    runInEdtAndWait {
      WriteAction.run<Throwable> {
        VfsUtil.saveText(fixture.file.virtualFile, newText)
      }
      fixture.checkResult(newText)
    }
  }
}
