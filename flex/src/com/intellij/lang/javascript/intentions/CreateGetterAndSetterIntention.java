package com.intellij.lang.javascript.intentions;

import com.intellij.lang.javascript.DialectOptionHolder;
import com.intellij.lang.javascript.generation.ActionScriptGenerateAccessorHandler;
import com.intellij.lang.javascript.generation.JSNamedElementNode;
import com.intellij.lang.javascript.generation.JavaScriptGenerateAccessorHandler;
import com.intellij.openapi.util.Ref;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class CreateGetterAndSetterIntention extends JSCreateGetterAndSetterIntention{
  @Override
  protected boolean isAvailableForDialect(@Nullable DialectOptionHolder dialectOfElement) {
    return dialectOfElement != null && dialectOfElement.isECMA4;
  }

  @Override
  protected @NotNull JavaScriptGenerateAccessorHandler createHandler(@NotNull Ref<JSNamedElementNode> node) {
    return ActionScriptGenerateAccessorHandler.forNode(getGenerationMode(), node);
  }
}
