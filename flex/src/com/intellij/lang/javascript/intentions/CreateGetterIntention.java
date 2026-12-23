package com.intellij.lang.javascript.intentions;

import com.intellij.codeInspection.util.IntentionName;
import com.intellij.lang.javascript.JavaScriptBundle;
import com.intellij.lang.javascript.generation.JSGetterSetterGenerationMode;
import org.jetbrains.annotations.NotNull;

public final class CreateGetterIntention extends ActionScriptCreateAccessorIntentionBase {
  public CreateGetterIntention() {
    super(JSGetterSetterGenerationMode.Getter, "javascript.intention.create.getter");
  }

  @Override
  protected @IntentionName @NotNull String getDescription() {
    return JavaScriptBundle.message("javascript.intention.create.getter.desc");
  }
}
