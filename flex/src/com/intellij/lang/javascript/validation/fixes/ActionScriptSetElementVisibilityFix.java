// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.validation.fixes;

import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeListOwner;
import com.intellij.modcommand.ActionContext;
import com.intellij.modcommand.ModPsiUpdater;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Sets the visibility or the namespace of an ActionScript member with {@link ActionScriptAttributeListWrapper}.
 */
public final class ActionScriptSetElementVisibilityFix extends JSSetElementVisibilityFix {
  private final @Nullable JSAttributeList.AccessType myAccessType;
  private final @Nullable String myNamespaceName;

  public ActionScriptSetElementVisibilityFix(@NotNull JSAttributeListOwner element,
                                             @Nullable JSAttributeList.AccessType visibility,
                                             @Nullable String namespace) {
    super(element, visibility, namespace);
    myAccessType = visibility;
    myNamespaceName = namespace;
  }

  @Override
  protected void invoke(@NotNull ActionContext context, @NotNull JSAttributeListOwner element, @NotNull ModPsiUpdater updater) {
    ActionScriptAttributeListWrapper wrapper = new ActionScriptAttributeListWrapper(element);
    if (myAccessType != null) {
      wrapper.overrideAccessType(myAccessType);
    }
    else if (myNamespaceName != null) {
      wrapper.overrideNamespace(myNamespaceName);
    }
    else {
      return;
    }
    wrapper.applyTo(element, true);
  }
}
