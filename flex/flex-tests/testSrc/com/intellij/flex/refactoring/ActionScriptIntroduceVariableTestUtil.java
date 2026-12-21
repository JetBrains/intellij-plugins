// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.flex.refactoring;

import com.intellij.codeInsight.template.impl.TemplateManagerImpl;
import com.intellij.codeInsight.template.impl.TemplateState;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.application.impl.NonBlockingReadActionImpl;
import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.ui.popup.JBPopup;
import com.intellij.openapi.ui.popup.ListPopup;
import com.intellij.openapi.util.Disposer;
import com.intellij.psi.impl.source.tree.injected.InjectedLanguageEditorUtil;
import com.intellij.refactoring.InplaceIntroduceTestUtil;
import com.intellij.refactoring.introduce.inplace.OccurrencesChooser;
import com.intellij.testFramework.EdtTestUtil;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.ui.UiInterceptors;
import com.intellij.ui.awt.RelativePoint;
import com.intellij.ui.components.JBList;
import com.intellij.util.ui.UIUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.TestOnly;

import javax.swing.ListModel;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Runs the "Introduce Variable" action as the IDE does, in the in-place mode.
 * The action gets the handler of the file language, so an ActionScript test uses the ActionScript handler.
 * The checks use only the platform test framework.
 */
@TestOnly
public final class ActionScriptIntroduceVariableTestUtil {
  /** Selects the last expression, as the old JavaScript test fixture did. */
  public static final Function<List<String>, String> LAST_EXPRESSION = options -> options.get(options.size() - 1);

  /** Selects the first expression. */
  public static final Function<List<String>, String> FIRST_EXPRESSION = options -> options.get(0);

  private ActionScriptIntroduceVariableTestUtil() {
  }

  /**
   * Configures {@code <testName><extension>}, introduces a variable with the action, and checks {@code <testName>_after<extension>}.
   *
   * @param name               the name to type in the in-place template, or null to keep the suggested name
   * @param replaceAll         true replaces all occurrences, false replaces only the selected occurrence
   * @param expressionChooser  selects one of the texts in the popup of the expressions
   */
  public static void doTest(@NotNull CodeInsightTestFixture fixture,
                            @NotNull String testName,
                            @NotNull String extension,
                            @Nullable String name,
                            boolean replaceAll,
                            @NotNull Function<List<String>, String> expressionChooser) {
    EdtTestUtil.runInEdtAndWait(() -> fixture.configureByFile(testName + extension));
    introduce(fixture, name, replaceAll, expressionChooser);
    EdtTestUtil.runInEdtAndWait(() -> fixture.checkResultByFile(testName + "_after" + extension));
  }

  /**
   * Introduces a variable with the action in the configured editor, and finishes the in-place template.
   * Call it from any thread.
   */
  public static void introduce(@NotNull CodeInsightTestFixture fixture,
                               @Nullable String name,
                               boolean replaceAll,
                               @NotNull Function<List<String>, String> expressionChooser) {
    Disposable popups = Disposer.newDisposable();
    try {
      UiInterceptors.registerPersistent(popups, new IntroducePopupInterceptor(replaceAll, expressionChooser));
      InplaceIntroduceTestUtil.withInplaceRename(fixture, () -> {
        InplaceIntroduceTestUtil.runInCommand(fixture.getProject(), () -> {
          fixture.performEditorAction("IntroduceVariable");
          waitForHandler();
        });
        EdtTestUtil.runInEdtAndWait(() -> {
          Editor editor = InjectedLanguageEditorUtil.getTopLevelEditor(fixture.getEditor());
          TemplateState state = TemplateManagerImpl.getTemplateState(editor);
          if (state == null) return;
          if (name != null) {
            fixture.type(name);
          }
          WriteCommandAction.runWriteCommandAction(fixture.getProject(), () -> state.gotoEnd(false));
          PlatformTestUtil.dispatchAllEventsInIdeEventQueue();
        });
      });
    }
    finally {
      Disposer.dispose(popups);
    }
  }

  /**
   * Waits for the non-blocking read actions of the handler: the chooser of the expression and the check of the selected expression.
   * Rethrows the exception of such an action, for example, the error hint of the refactoring.
   */
  static void waitForHandler() {
    for (int i = 0; i < 3; i++) {
      try {
        NonBlockingReadActionImpl.waitForAsyncTaskCompletion();
      }
      catch (RuntimeException e) {
        Throwable cause = e.getCause();
        throw e.getClass() == RuntimeException.class && cause instanceof RuntimeException runtimeCause ? runtimeCause : e;
      }
      PlatformTestUtil.dispatchAllEventsInIdeEventQueue();
    }
  }

  /**
   * Answers the popup of the expressions with {@code expressionChooser},
   * and the popup of the occurrences with "replace all" or "replace this occurrence only".
   */
  private static final class IntroducePopupInterceptor extends UiInterceptors.PersistentUiInterceptor<JBPopup> {
    private final boolean myReplaceAll;
    private final Function<List<String>, String> myExpressionChooser;

    IntroducePopupInterceptor(boolean replaceAll, @NotNull Function<List<String>, String> expressionChooser) {
      super(JBPopup.class);
      myReplaceAll = replaceAll;
      myExpressionChooser = expressionChooser;
    }

    @Override
    public boolean shouldIntercept(@NotNull JBPopup component) {
      return true;
    }

    @Override
    protected void doIntercept(@NotNull JBPopup popup, @Nullable RelativePoint owner) {
      JBList<?> list = UIUtil.findComponentOfType(popup.getContent(), JBList.class);
      assertNotNull(list, "The popup has no list: " + popup.getContent());
      ListModel<?> model = list.getModel();
      List<Object> items = new ArrayList<>();
      for (int i = 0; i < model.getSize(); i++) {
        items.add(model.getElementAt(i));
      }

      int index;
      if (items.get(0) instanceof OccurrencesChooser.ReplaceChoice) {
        index = items.indexOf(myReplaceAll ? OccurrencesChooser.ReplaceChoice.ALL : OccurrencesChooser.ReplaceChoice.NO);
      }
      else {
        List<String> texts = new ArrayList<>();
        for (Object item : items) {
          texts.add(item.toString());
        }
        index = texts.indexOf(myExpressionChooser.apply(texts));
      }
      assertTrue(index >= 0, "No item to select in " + items);

      list.setSelectedIndex(index);
      assertTrue(popup.canClose());
      if (popup instanceof ListPopup listPopup) {
        listPopup.handleSelect(true);
      }
      popup.closeOk(null);
    }
  }
}
