// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.flex.refactoring;

import com.intellij.lang.javascript.psi.JSExpression;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.refactoring.introduce.JSIntroducedExpressionUtil;
import com.intellij.lang.javascript.refactoring.introduceField.ActionScriptIntroduceFieldHandler;
import com.intellij.lang.javascript.refactoring.introduceField.JSFieldInplaceIntroducer;
import com.intellij.lang.javascript.refactoring.introduceField.JSIntroduceFieldSettings;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Pair;
import com.intellij.openapi.util.TextRange;
import com.intellij.psi.PsiElement;
import com.intellij.refactoring.introduce.inplace.OccurrencesChooser;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.TestOnly;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The ActionScript "Introduce Field" handler with fixed settings instead of the dialog.
 */
@TestOnly
final class TestActionScriptIntroduceFieldHandler extends ActionScriptIntroduceFieldHandler {
  private final String myName;
  private final boolean myReplaceAll;
  private final JSAttributeList.AccessType myAccessType;
  private final JSIntroduceFieldSettings.InitializationPlace myInitializationPlace;

  TestActionScriptIntroduceFieldHandler(@NotNull String name,
                                        boolean replaceAll,
                                        @NotNull JSAttributeList.AccessType accessType,
                                        @NotNull JSIntroduceFieldSettings.InitializationPlace initializationPlace) {
    myName = name;
    myReplaceAll = replaceAll;
    myAccessType = accessType;
    myInitializationPlace = initializationPlace;
  }

  /**
   * Gives the settings that the dialog gives when the user accepts the initial type.
   */
  @Override
  protected JSIntroduceFieldSettings getSettings(Project project,
                                                 Editor editor,
                                                 Pair<JSExpression, TextRange> expressionDescriptor,
                                                 JSExpression[] occurrences,
                                                 PsiElement scope) {
    Collection<JSIntroduceFieldSettings.InitializationPlace> places = calculateAvailableInitializationPlaces(expressionDescriptor, occurrences);
    assertTrue(places.contains(myInitializationPlace), "The place " + myInitializationPlace + " is not in " + places);
    String type = JSIntroducedExpressionUtil.willReplacePartOfExpression(expressionDescriptor)
                  ? null
                  : JSFieldInplaceIntroducer.getFieldType(expressionDescriptor.first);
    return new JSIntroduceFieldSettings() {
      @Override
      public String getVariableName() {
        return myName;
      }

      @Override
      public String getVariableType() {
        return type;
      }

      @Override
      public boolean isReplaceAllOccurrences() {
        return myReplaceAll;
      }

      @Override
      public JSAttributeList.AccessType getAccessType() {
        return myAccessType;
      }

      @Override
      public InitializationPlace getInitializationPlace() {
        return myInitializationPlace;
      }

      @Override
      public Collection<InitializationPlace> getAllPlaces() {
        return places;
      }

      @Override
      public boolean isMakeReadonly() {
        return false;
      }
    };
  }

  @Override
  protected void chooseOccurrencesToReplace(Editor editor,
                                            Map<OccurrencesChooser.ReplaceChoice, List<JSExpression>> occurrencesMap,
                                            Consumer<? super OccurrencesChooser.ReplaceChoice> callback) {
    callback.accept(OccurrencesChooser.ReplaceChoice.ALL);
  }
}
