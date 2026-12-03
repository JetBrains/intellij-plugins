// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.config;

import com.intellij.ide.todo.TodoConfiguration;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiFileFactory;
import com.intellij.psi.search.PsiTodoSearchHelper;
import com.intellij.psi.search.TodoItem;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.intellij.terraform.hcl.HclFileType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Comparator;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@TestApplication
public class HCLTodoTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();
  private final TestFixture<CodeInsightTestFixture> codeInsightFixture = sharedCodeInsightFixture(projectFixture);

  @Test
  public void testDetectedInSingleLineComments() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    assertTrue(TodoConfiguration.getInstance().isMultiLine());

    PsiFile file = ReadAction.computeBlocking(() -> PsiFileFactory.getInstance(myFixture.getProject()).createFileFromText("a." + HclFileType.INSTANCE.getDefaultExtension(), HclFileType.INSTANCE, """

      // todo: single line

      # todo: single line

      // todo: first part
      #        second part
      """
    ));
    PsiTodoSearchHelper helper = PsiTodoSearchHelper.getInstance(myFixture.getProject());
    TodoItem[] items;

    items = helper.findTodoItemsLight(file);
    Arrays.sort(items, Comparator.comparingInt(o -> o.getTextRange().getStartOffset()));
    assertEquals(3, items.length);
    assertThat(items[0].getAdditionalTextRanges()).isEmpty();
    assertThat(items[1].getAdditionalTextRanges()).isEmpty();
    assertThat(items[2].getAdditionalTextRanges()).isNotEmpty();
  }

  @Test
  public void testDetectedInMultiLineComments() {
    CodeInsightTestFixture myFixture = codeInsightFixture.get();
    assertTrue(TodoConfiguration.getInstance().isMultiLine());

    PsiFile file = ReadAction.computeBlocking(() -> PsiFileFactory.getInstance(myFixture.getProject()).createFileFromText("a." + HclFileType.INSTANCE.getDefaultExtension(), HclFileType.INSTANCE, """

      /* todo: single line */

      /*
      todo: single line
      */

      /* todo: first part
              second part*/
      """
    ));
    PsiTodoSearchHelper helper = PsiTodoSearchHelper.getInstance(myFixture.getProject());
    TodoItem[] items;

    items = helper.findTodoItemsLight(file);
    Arrays.sort(items, Comparator.comparingInt(o -> o.getTextRange().getStartOffset()));
    assertEquals(3, items.length);
    assertThat(items[0].getAdditionalTextRanges()).isEmpty();
    assertThat(items[1].getAdditionalTextRanges()).isEmpty();
    assertThat(items[2].getAdditionalTextRanges()).isNotEmpty();
  }
}
