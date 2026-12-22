// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma

import com.intellij.ide.structureView.StructureViewTreeElement
import com.intellij.ide.util.treeView.smartTree.TreeElement
import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.readAction
import com.intellij.openapi.editor.ex.EditorEx
import com.intellij.openapi.editor.highlighter.EditorHighlighter
import com.intellij.openapi.editor.highlighter.EditorHighlighterFactory
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.junit5.TestApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.assertj.core.api.Assertions.assertThat
import org.intellij.prisma.ide.structureview.PrismaStructureViewElement
import org.intellij.prisma.lang.PrismaFileType
import org.junit.jupiter.api.Test

@TestApplication
class PrismaContractEditorTest {
  private val prisma: PrismaFixture by prismaFixture("")

  @Test
  fun testStructureView(): Unit = timeoutRunBlocking {
    val file = prisma.fixture.configureByText(PrismaFileType, """
      // use prisma-8
      capabilities {
        +postgres18
        db /* why */ .returning
        returning
      }

      capabilities mixin Reporting {
        db.lateral
      }

      types {
        Email = String
      }

      namespace auth {
        model User {
          email Email
        }
      }

      model mixin Timestamps {
        createdAt DateTime
      }

      namespace mixin {}

      policy_select own {
        using = sql`true`
      }

      client {
        enabled = true
      }

      enum {
        A
      }
    """.trimIndent())
    val tree = readAction { render(PrismaStructureViewElement(file), 0) }
    assertThat(tree).isEqualTo("""
      contract.prisma
        capabilities
          db.returning
        Reporting
          db.lateral
        types
          Email
        auth
          User
            email: Email
        Timestamps
          createdAt: DateTime
        namespace
        own
          using
        client
          enabled
        enum
          A
    """.trimIndent().replace("contract.prisma", file.name) + "\n")
  }

  @Test
  fun testRenameMixinToContractIdentifier(): Unit = timeoutRunBlocking {
    withContext(Dispatchers.EDT) {
      prisma.fixture.configureByText(PrismaFileType, "// use prisma-8\nmodel mixin <caret>Base {\n  id Int\n}\n")
      prisma.fixture.renameElementAtCaret("_base")
      assertThat(prisma.fixture.editor.document.text).isEqualTo("// use prisma-8\nmodel mixin _base {\n  id Int\n}\n")
    }
  }

  /**
   * Prisma 8 accepts block comments, as Prisma 7 does, so a contract uses the commenter of a Prisma 7 file.
   */
  @Test
  fun testBlockComment(): Unit = timeoutRunBlocking {
    withContext(Dispatchers.EDT) {
      prisma.fixture.configureByText(PrismaFileType, "// use prisma-8\nmodel M {\n  <selection>id Int</selection>\n}\n")
      prisma.fixture.performEditorAction("CommentByBlockComment")
      assertThat(prisma.fixture.editor.document.text).contains("/*id Int*/")
      prisma.fixture.performEditorAction("CommentByBlockComment")
      assertThat(prisma.fixture.editor.document.text).doesNotContain("/*")
    }
  }

  @Test
  fun testHighlighterAfterEdits(): Unit = timeoutRunBlocking {
    withContext(Dispatchers.EDT) {
      prisma.fixture.configureByText(PrismaFileType, "// use prisma-8<caret>\nmodel M {\n  id String @default(sql`x`)\n  name 'a'\n}\n")
      val directiveEnd = prisma.fixture.caretOffset
      // The edit breaks the directive, so the rest of the file uses the Prisma 7 rules
      prisma.fixture.type("x")
      assertHighlighterInSync()
      prisma.fixture.performEditorAction("EditorBackSpace")
      assertHighlighterInSync()
      prisma.fixture.editor.caretModel.moveToOffset(prisma.fixture.editor.document.text.indexOf("'a'"))
      prisma.fixture.type("`b ")
      assertHighlighterInSync()
      prisma.fixture.editor.caretModel.moveToOffset(directiveEnd)
      prisma.fixture.type("\nmodel N {}")
      assertHighlighterInSync()
    }
  }

  @Test
  fun testHighlighterAfterUnterminatedBacktickString(): Unit = timeoutRunBlocking {
    withContext(Dispatchers.EDT) {
      // A later backtick closes an unterminated backtick string, so the string changes after an edit far below it
      prisma.fixture.configureByText(PrismaFileType, "// use prisma-8\nmodel M {\n  a String @x(`open\n}\n\nmodel N {\n  b Int<caret>\n}\n")
      prisma.fixture.type(" `")
      assertHighlighterInSync()
      prisma.fixture.performEditorAction("EditorBackSpace")
      assertHighlighterInSync()
    }
  }

  private fun assertHighlighterInSync() {
    val editor = prisma.fixture.editor as EditorEx
    val fresh = EditorHighlighterFactory.getInstance().createEditorHighlighter(prisma.fixture.project, PrismaFileType)
    fresh.setText(editor.document.immutableCharSequence)
    assertThat(tokens(editor.highlighter)).isEqualTo(tokens(fresh))
  }

  private fun tokens(highlighter: EditorHighlighter): List<String> {
    val iterator = highlighter.createIterator(0)
    return buildList {
      while (!iterator.atEnd()) {
        add("${iterator.tokenType} ${iterator.start}-${iterator.end}")
        iterator.advance()
      }
    }
  }

  private fun render(element: TreeElement, depth: Int): String = buildString {
    append("  ".repeat(depth)).append((element as StructureViewTreeElement).presentation.presentableText).append('\n')
    for (child in element.children) append(render(child, depth + 1))
  }
}
