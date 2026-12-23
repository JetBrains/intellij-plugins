package com.intellij.lang.javascript.validation.fixes;

import com.intellij.codeInsight.intention.IntentionAction;
import com.intellij.codeInspection.LocalQuickFix;
import com.intellij.util.Consumer;

public interface CreateClassIntentionWithCallback extends IntentionAction, LocalQuickFix {

  /**
   * Consumer is invoked after successful class creation, created class FQN is passed to consumer. It can be used to update class reference.
   *
   */
  void setCreatedClassFqnConsumer(final Consumer<? super String> consumer);

  @Override
  default boolean startInWriteAction() {
    return false;
  }
}
