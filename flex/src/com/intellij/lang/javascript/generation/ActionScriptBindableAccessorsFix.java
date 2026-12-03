// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.generation;

import com.intellij.codeInsight.template.Template;
import com.intellij.javascript.flex.mxml.FlexCommonTypeNames;
import com.intellij.lang.javascript.flex.ImportUtils;
import com.intellij.lang.javascript.flex.XmlBackedJSClassImpl;
import com.intellij.lang.javascript.formatter.JSCodeStyleSettings;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSNamedElement;
import com.intellij.lang.javascript.psi.JSParameterList;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.impl.JSPsiImplUtils;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.lang.javascript.refactoring.util.JSFunctionsRefactoringUtil;
import com.intellij.lang.javascript.validation.fixes.BaseCreateMembersFix;
import com.intellij.lang.javascript.validation.fixes.CreateJSVariableIntentionAction;
import com.intellij.lang.javascript.validation.fixes.JSAttributeListWrapper;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Pair;
import com.intellij.openapi.util.Ref;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.search.PsiElementProcessor;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.util.IncorrectOperationException;
import org.jetbrains.annotations.NotNull;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collection;

import static com.intellij.lang.javascript.refactoring.util.JSFunctionsRefactoringUtil.PARAMETER_NAME;

/**
 * Generates ActionScript accessors that dispatch a change event for a bindable property.
 */
final class ActionScriptBindableAccessorsFix extends JavaScriptGenerateAccessorHandler.MyBaseCreateMethodsFix {
  private final @NotNull EventBinder myEventBinder;

  ActionScriptBindableAccessorsFix(@NotNull JSGetterSetterGenerationMode mode,
                                   @NotNull JSClass jsClass,
                                   @NotNull EventBinder eventBinder,
                                   boolean makePrivate) {
    super(mode, jsClass, makePrivate, null);
    myEventBinder = eventBinder;
  }

  static @NotNull BaseCreateMembersFix<JSNamedElement> createGetterAndSetterFix(@NotNull JSClass jsClass,
                                                                               @NotNull EventBinder eventBinder,
                                                                               boolean makePrivate) {
    ActionScriptBindableAccessorsFix generateGetterFix =
      new ActionScriptBindableAccessorsFix(JSGetterSetterGenerationMode.Getter, jsClass, eventBinder, makePrivate);
    ActionScriptBindableAccessorsFix generateSetterFix =
      new ActionScriptBindableAccessorsFix(JSGetterSetterGenerationMode.Setter, jsClass, eventBinder, makePrivate);
    return new BaseCreateMembersFix<>(jsClass) {
      @Override
      public void invoke(final @NotNull Project project, final Editor editor, final PsiFile file) throws IncorrectOperationException {
        evalAnchor(editor, file);

        for (JSNamedElement e : getElementsToProcess()) {
          generateGetterFix.fixName(e);
          anchor = doAddOneMethod(project, generateGetterFix.buildFunctionText(e, null), anchor);
          anchor = doAddOneMethod(project, generateSetterFix.buildFunctionText(e, null), anchor);
        }
        generateSetterFix.createEventConstantAndImportEventIfNeeded(project, editor, anchor, getElementsToProcess());
      }
    };
  }

  @Override
  public void invoke(final @NotNull Project project, final Editor editor, final PsiFile file) throws IncorrectOperationException {
    super.invoke(project, editor, file);
    createEventConstantAndImportEventIfNeeded(project, editor, anchor, getElementsToProcess());
  }

  void createEventConstantAndImportEventIfNeeded(final Project project,
                                                 final Editor editor,
                                                 final PsiElement importContext,
                                                 final Collection<JSNamedElement> variables) {
    if ((myMode == JSGetterSetterGenerationMode.Setter || myMode == JSGetterSetterGenerationMode.GetterAndSetter) &&
        myEventBinder.isBindEvent()) {
      ImportUtils.importAndShortenReference(FlexCommonTypeNames.FLASH_EVENT_FQN, importContext, true, false);
      if (myEventBinder.isCreateEventConstant()) {
        createEventConstant(project, editor, variables);
      }
    }
  }

  private void createEventConstant(final Project project, final Editor editor, final Collection<JSNamedElement> variables) {
    final Collection<Pair<String,String>> varNameAndAccessorNameList = new ArrayList<>(variables.size());
    for (final JSNamedElement variable : variables) {
      varNameAndAccessorNameList.add(Pair.create(variable.getName(), buildName(variable)));
    }

    PsiDocumentManager.getInstance(project).doPostponedOperationsAndUnblockDocument(editor.getDocument());

    for (final Pair<String, String> varNameAndAccessorName : varNameAndAccessorNameList) {
      final String eventName = myEventBinder.getEventName(varNameAndAccessorName.first);
      final String eventConstantName = myEventBinder.getEventConstantName(varNameAndAccessorName.first);
      if (myJsClass instanceof XmlBackedJSClassImpl) {
        ((XmlBackedJSClassImpl)myJsClass).clearCaches(); // otherwise findFunctionByNameAndKind(..) returns null, but getFunctions() contains requested function
      }
      final JSFunction jsFunction = ((JSClass)myJsClass).findFunctionByNameAndKind(varNameAndAccessorName.second, JSFunction.FunctionKind.SETTER);

      final PsiElement eventConstantIdentifier = findEventConstantIdentifier(jsFunction, eventConstantName);
      if (eventConstantIdentifier != null && eventConstantIdentifier.isValid()) {
        final String constantDeclaration =
          MessageFormat.format("public static const {0}:String = \"{1}\";", eventConstantName, eventName);

        new CreateJSVariableIntentionAction(eventConstantName, true, true, false) {

          @Override
          protected void buildTemplate(final Template template,
                                       final JSReferenceExpression referenceExpression,
                                       final boolean staticContext,
                                       final @NotNull PsiElement anchorParent) {
            template.addTextSegment(constantDeclaration);
          }

          public void apply(final PsiElement psiElement) {
            applyFix(project, psiElement, psiElement.getContainingFile(), editor);
          }
        }.apply(eventConstantIdentifier);
      }
    }
  }

  private static PsiElement findEventConstantIdentifier(final PsiElement psiElement, final String eventConstantName) {
    final Ref<PsiElement> elementRef = new Ref<>();
    PsiTreeUtil.processElements(psiElement, new PsiElementProcessor() {
      @Override
      public boolean execute(final @NotNull PsiElement element) {
        if (element instanceof JSReferenceExpression && element.getText().equals(eventConstantName)) {
          elementRef.set(element);
          return false;
        }
        return true;
      }
    });

    return elementRef.get();
  }

  @Override
  protected String buildFunctionBodyText(final String retType, final JSParameterList parameterList, final JSNamedElement func) {
    if (myMode != JSGetterSetterGenerationMode.Setter || !myEventBinder.isBindEvent()) {
      return super.buildFunctionBodyText(retType, parameterList, func);
    }
    final String semicolon = JSCodeStyleSettings.getSettings(func).USE_SEMICOLON_AFTER_STATEMENT ? ";" : "";
    final String innerFieldName = func.getUserData(INNER_FIELD_NAME);
    final String varName = innerFieldName != null ? innerFieldName : JSPsiImplUtils.getNameOrComputedPropertyName(func, false);
    final String quotedEventNameOrConstant = myEventBinder.isCreateEventConstant()
                                             ? myEventBinder.getEventConstantName(varName)
                                             : "\"" + myEventBinder.getEventName(varName) + "\"";
    final String dispatchEvent = "\ndispatchEvent(new Event(" + quotedEventNameOrConstant + "))" + semicolon;
    final String checkNeedEvent = "if(" + varName + "==" + PARAMETER_NAME + ") return" + semicolon + "\n";
    return new JSFunctionsRefactoringUtil.AccessorsGenerator(myJsClass, StringUtil.notNullize(varName)).setter()
      .setQualifier(myQualifier).setNamedElement(func).setBeforeText(checkNeedEvent).setAfterText(dispatchEvent).generate();
  }

  @Override
  protected void adjustAttributeList(JSAttributeListWrapper attributeListWrapper, final JSNamedElement function) {
    super.adjustAttributeList(attributeListWrapper, function);
    if (myMode == JSGetterSetterGenerationMode.Getter && myEventBinder.isBindEvent()) {
      attributeListWrapper.addAttribute(JSResolveUtil.BINDABLE_ATTR_NAME, "event", myEventBinder.getEventName(function.getName()));
    }
  }
}
