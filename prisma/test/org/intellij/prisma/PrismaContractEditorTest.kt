// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma

import com.intellij.ide.structureView.StructureViewTreeElement
import com.intellij.ide.util.treeView.smartTree.TreeElement
import com.intellij.openapi.editor.ex.EditorEx
import com.intellij.openapi.editor.highlighter.EditorHighlighter
import com.intellij.openapi.editor.highlighter.EditorHighlighterFactory
import org.assertj.core.api.Assertions.assertThat
import org.intellij.prisma.ide.structureview.PrismaStructureViewElement
import org.intellij.prisma.lang.PrismaFileType

class PrismaContractEditorTest : PrismaTestCase("") {
  fun testStructureView() {
    val file = myFixture.configureByText(PrismaFileType, """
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
    val tree = render(PrismaStructureViewElement(file), 0)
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

  fun testRenameMixinToContractIdentifier() {
    myFixture.configureByText(PrismaFileType, "// use prisma-8\nmodel mixin <caret>Base {\n  id Int\n}\n")
    myFixture.renameElementAtCaret("_base")
    assertThat(myFixture.editor.document.text).isEqualTo("// use prisma-8\nmodel mixin _base {\n  id Int\n}\n")
  }

  /**
   * Prisma 8 accepts block comments, as Prisma 7 does, so a contract uses the commenter of a Prisma 7 file.
   */
  fun testBlockComment() {
    myFixture.configureByText(PrismaFileType, "// use prisma-8\nmodel M {\n  <selection>id Int</selection>\n}\n")
    myFixture.performEditorAction("CommentByBlockComment")
    assertThat(myFixture.editor.document.text).contains("/*id Int*/")
    myFixture.performEditorAction("CommentByBlockComment")
    assertThat(myFixture.editor.document.text).doesNotContain("/*")
  }

  fun testHighlighterAfterEdits() {
    myFixture.configureByText(PrismaFileType, "// use prisma-8<caret>\nmodel M {\n  id String @default(sql`x`)\n  name 'a'\n}\n")
    val directiveEnd = myFixture.caretOffset
    // The edit breaks the directive, so the rest of the file uses the Prisma 7 rules
    myFixture.type("x")
    assertHighlighterInSync()
    myFixture.performEditorAction("EditorBackSpace")
    assertHighlighterInSync()
    myFixture.editor.caretModel.moveToOffset(myFixture.editor.document.text.indexOf("'a'"))
    myFixture.type("`b ")
    assertHighlighterInSync()
    myFixture.editor.caretModel.moveToOffset(directiveEnd)
    myFixture.type("\nmodel N {}")
    assertHighlighterInSync()
  }

  fun testHighlighterAfterUnterminatedBacktickString() {
    // A later backtick closes an unterminated backtick string, so the string changes after an edit far below it
    myFixture.configureByText(PrismaFileType, "// use prisma-8\nmodel M {\n  a String @x(`open\n}\n\nmodel N {\n  b Int<caret>\n}\n")
    myFixture.type(" `")
    assertHighlighterInSync()
    myFixture.performEditorAction("EditorBackSpace")
    assertHighlighterInSync()
  }

  private fun assertHighlighterInSync() {
    val editor = myFixture.editor as EditorEx
    val fresh = EditorHighlighterFactory.getInstance().createEditorHighlighter(project, PrismaFileType)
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
