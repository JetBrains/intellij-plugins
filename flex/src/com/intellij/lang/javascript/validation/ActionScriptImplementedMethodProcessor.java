// Copyright 2000-2024 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.validation;

import com.intellij.lang.javascript.flex.ActionScriptPsiExtensions;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSVariable;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.impl.ActionScriptClassBase;
import com.intellij.lang.javascript.psi.impl.JSPsiImplUtils;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.CompletionResultSink;
import com.intellij.lang.javascript.psi.resolve.JSCollectMembersToImplementProcessor;
import com.intellij.lang.javascript.psi.resolve.JSInheritanceUtil;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.lang.javascript.psi.resolve.JSSinkResolveProcessor;
import com.intellij.lang.javascript.psi.resolve.ResultSink;
import com.intellij.lang.javascript.psi.util.JSClassUtils;
import com.intellij.psi.PsiElement;
import com.intellij.psi.ResolveState;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import static com.intellij.lang.javascript.psi.resolve.JSInheritanceUtil.SearchedMemberType.Fields;

/**
 * @author Maxim.Mossienko
 */
public abstract class ActionScriptImplementedMethodProcessor extends JSCollectMembersToImplementProcessor {

  public static Collection<JSFunction> collectFunctionsToImplement(@NotNull JSClass clazz) {
    final JSFunctionCollector alreadyUsedMethods = new JSFunctionCollector();
    ActionScriptImplementedMethodProcessor processor = new ActionScriptImplementedMethodProcessor(clazz) {

      @Override
      protected void addNonImplementedFunction(final JSFunction function) {
        if (alreadyUsedMethods.findFunctionWithTheSameKind(function.getName(), function.getKind()) != null) return;
        alreadyUsedMethods.add(function);
      }
    };

    JSResolveUtil.processInterfaceMembers(clazz, processor);
    return alreadyUsedMethods.getFunctions();
  }

  protected final @NotNull JSClass myJsClass;
  private JSSinkResolveProcessor myInterfacesProcessor;

  public ActionScriptImplementedMethodProcessor(final @NotNull JSClass jsClass) {
    super(null, false);
    myJsClass = jsClass;
  }


  /**
   * Unlike the JavaScript variant, it skips the interfaces that a class with bindable members implements implicitly.
   */
  @Override
  public boolean execute(final @NotNull PsiElement element, final @NotNull ResolveState state) {
    if (!(element instanceof JSClass jsClass)) return true;

    if (!shouldProcessClass(jsClass)) {
      return false;
    }

    JSSinkResolveProcessor processor = getInterfacesProcessor();
    Collection<JSClass> implicitlyImplemented =
      jsClass instanceof ActionScriptClassBase<?> classBase ? classBase.getImplicitlyDeclaredInterfaces() : Collections.emptyList();
    for (JSClass implementedInterface : jsClass.getImplementedInterfaces()) {
      if (!JSClassUtils.isAllowImplementation(implementedInterface, place)) continue;
      if (implicitlyImplemented.contains(implementedInterface)) continue;

      if (!implementedInterface.processDeclarations(processor, ResolveState.initial(), implementedInterface, implementedInterface)) {
        break;
      }
    }

    List<PsiElement> results = processor.getResults();
    if (results != null) {
      processMembers(results);
    }
    return false;
  }

  private @NotNull JSSinkResolveProcessor getInterfacesProcessor() {
    if (myInterfacesProcessor == null) {
      myInterfacesProcessor = Objects.requireNonNull(ActionScriptPsiExtensions.getInstance().newCollectMembersToImplementProcessor(createResultSink()));
    }
    return myInterfacesProcessor;
  }

  @Override
  protected @NotNull ResultSink createResultSink() {
    return new CompletionResultSink(place, null);
  }

  @Override
  protected void processMembers(@NotNull List<? extends PsiElement> results) {
    JSFunctionCollector functionsCollector = null;

    for (PsiElement _function : results) {
      if (!(_function instanceof JSFunction function)) {
        continue;
      }
      final String name = function.getName();
      if (name == null) continue;

      if (functionsCollector == null) {
        functionsCollector = collectVisibleFunctions();
      }

      JSFunction o = functionsCollector.findFunctionWithTheSameKind(name, function.getKind());

      if (o == null) {
        if (JSPsiImplUtils.isGetterOrSetter(function)) {
          JSVariable var = (JSVariable)JSInheritanceUtil.findMember(name, myJsClass, Fields, null, true);
          if (var != null && ActionScriptResolveUtil.fieldIsImplicitAccessorMethod(function, var)) {
            continue;
          }
        }
        addNonImplementedFunction(function);
      }
      else {
        addImplementedFunction(function, o);
      }
    }
  }

  private @NotNull JSFunctionCollector collectVisibleFunctions() {
    return JSFunctionCollector.collectAllVisibleClassFunctions(myJsClass, null, jsFunction -> {
      final JSAttributeList attributeList = jsFunction.getAttributeList();
      if (!JSInheritanceUtil.canHaveSuperMember(attributeList)) {
        return false;
      }
      PsiElement parentClass = ActionScriptResolveUtil.findParent(jsFunction);
      if (attributeList.getAccessType() != JSAttributeList.AccessType.PUBLIC && myJsClass != parentClass) {
        return false;
      }
      return true;
    });

  }

  protected void addImplementedFunction(final JSFunction interfaceFunction, final JSFunction implementationFunction) {
  }

  protected abstract void addNonImplementedFunction(final JSFunction function);
}
