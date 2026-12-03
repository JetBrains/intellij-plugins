// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.generation;

import com.intellij.lang.javascript.psi.JSNamedElement;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.validation.fixes.BaseCreateMembersFix;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.util.Ref;
import com.intellij.psi.PsiElement;
import com.intellij.util.containers.ContainerUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.JComponent;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.util.Collection;

/**
 * Generates accessors and offers a change event for a bindable property of an {@code IEventDispatcher} class.
 */
public class ActionScriptGenerateAccessorHandler extends JavaScriptGenerateAccessorHandler {
  private BindablePropertiesForm myBindablePropertiesForm;

  public ActionScriptGenerateAccessorHandler(@NotNull JSGetterSetterGenerationMode mode, boolean skipMemberChooserDialog) {
    super(mode, skipMemberChooserDialog);
  }

  public ActionScriptGenerateAccessorHandler(@NotNull JSGetterSetterGenerationMode mode) {
    super(mode);
  }

  /**
   * Creates a handler without the member chooser that generates the accessors of the element in {@code node}.
   */
  public static @NotNull JavaScriptGenerateAccessorHandler forNode(@NotNull JSGetterSetterGenerationMode mode,
                                                                   @NotNull Ref<JSNamedElementNode> node) {
    return new ActionScriptGenerateAccessorHandler(mode, true) {
      @Override
      protected void collectCandidates(final PsiElement clazz, final Collection<JSChooserElementNode> candidates) {
        ContainerUtil.addIfNotNull(candidates, node.get());
      }
    };
  }

  @Override
  protected @Nullable JComponent getOptionsComponent(final PsiElement jsClass, final Collection<JSChooserElementNode> candidates) {
    JComponent makePrivate = super.getOptionsComponent(jsClass, candidates);
    if (ApplicationManager.getApplication().isUnitTestMode() ||
        !(jsClass instanceof JSClass) ||
        !ActionScriptEventDispatchUtils.isEventDispatcher((JSClass)jsClass)) {
      return makePrivate;
    }

    myBindablePropertiesForm =
      new BindablePropertiesForm(jsClass.getProject(),
                                 myMode == JSGetterSetterGenerationMode.Setter || myMode == JSGetterSetterGenerationMode.GetterAndSetter);
    if (makePrivate == null) {
      return myBindablePropertiesForm.getMainPanel();
    }
    JPanel panel = new JPanel(new BorderLayout());
    panel.add(myBindablePropertiesForm.getMainPanel(), BorderLayout.CENTER);
    panel.add(makePrivate, BorderLayout.SOUTH);
    return panel;
  }

  @Override
  protected BaseCreateMembersFix<JSNamedElement> createFix(final PsiElement jsClass) {
    final EventBinder eventBinder = ApplicationManager.getApplication().isUnitTestMode() && jsClass instanceof JSClass
                                    ? ActionScriptEventDispatchUtils.createTestEventBinder((JSClass)jsClass)
                                    : myBindablePropertiesForm;
    if (eventBinder == null || !eventBinder.isBindEvent()) {
      return super.createFix(jsClass);
    }

    if (myMode == JSGetterSetterGenerationMode.GetterAndSetter) {
      return ActionScriptBindableAccessorsFix.createGetterAndSetterFix((JSClass)jsClass, eventBinder, isMakePrivate());
    }
    return new ActionScriptBindableAccessorsFix(myMode, (JSClass)jsClass, eventBinder, isMakePrivate());
  }
}
