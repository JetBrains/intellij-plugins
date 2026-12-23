package com.intellij.lang.javascript.intentions;

import com.intellij.codeInspection.util.IntentionName;
import com.intellij.lang.javascript.JavaScriptBundle;
import com.intellij.lang.javascript.generation.JSGetterSetterGenerationMode;
import org.jetbrains.annotations.NotNull;

public final class CreateSetterIntention extends ActionScriptCreateAccessorIntentionBase {
  public CreateSetterIntention() {
    super(JSGetterSetterGenerationMode.Setter, "javascript.intention.create.setter");
  }

  @Override
  protected @IntentionName @NotNull String getDescription() {
    return JavaScriptBundle.message("javascript.intention.create.setter.desc");
  }
}
