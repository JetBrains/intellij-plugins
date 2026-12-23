package com.intellij.lang.javascript.intentions;

import com.intellij.codeInspection.util.IntentionName;
import com.intellij.lang.javascript.JavaScriptBundle;
import com.intellij.lang.javascript.generation.JSGetterSetterGenerationMode;
import org.jetbrains.annotations.NotNull;

public final class CreateGetterAndSetterIntention extends ActionScriptCreateAccessorIntentionBase {
  public CreateGetterAndSetterIntention() {
    super(JSGetterSetterGenerationMode.GetterAndSetter, "javascript.intention.create.getter.setter");
  }

  @Override
  protected @IntentionName @NotNull String getDescription() {
    return JavaScriptBundle.message("javascript.intention.create.getter.setter.desc");
  }
}
