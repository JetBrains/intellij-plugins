// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.psi.resolve;

import com.intellij.javascript.flex.resolve.ActionScriptResolveProcessor;
import com.intellij.lang.actionscript.psi.ActionScriptPsiImplUtil;
import com.intellij.lang.javascript.psi.JSField;
import com.intellij.lang.javascript.psi.JSFile;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeListOwner;
import com.intellij.lang.javascript.psi.ecmal4.JSQualifiedNamedElement;
import com.intellij.lang.javascript.psi.types.JSContext;
import com.intellij.lang.javascript.psi.util.JSMergeResolveProcessor;
import com.intellij.psi.PsiElement;
import com.intellij.psi.ResolveState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;

import static com.intellij.lang.javascript.psi.impl.JSPsiImplUtils.isGetterOrSetter;

/**
 * The ActionScript variant of {@code JSSuperMemberResolveProcessor}. It finds a member of a super class that a member overrides.
 * A member overrides only a member with the same namespace, and an internal member only from the same package.
 */
final class ActionScriptSuperMemberResolveProcessor extends ActionScriptResolveProcessor {
  private final PsiElement myContext;
  private final boolean myOnlyFunctions;
  private final String myNamespace;
  private final boolean myAcceptGetter;
  private final boolean myAcceptSetter;
  private final boolean myIsStaticContext;
  private final JSMergeResolveProcessor myProcessor;

  ActionScriptSuperMemberResolveProcessor(@NotNull String name,
                                          @NotNull PsiElement context,
                                          boolean onlyFunctions,
                                          @Nullable String namespace) {
    super(name, context);
    myContext = context;
    myProcessor = new JSMergeResolveProcessor(name, false);
    myOnlyFunctions = onlyFunctions;
    myNamespace = namespace;
    boolean isAccessor = context instanceof JSFunction function && isGetterOrSetter(function);
    myAcceptGetter = isAccessor && ((JSFunction)context).isGetProperty();
    myAcceptSetter = isAccessor && ((JSFunction)context).isSetProperty();
    myIsStaticContext = (context instanceof JSFunction || context instanceof JSField) &&
                        ((JSQualifiedNamedElement)context).getJSContext() == JSContext.STATIC;

    setLocalResolve(true);
    setToProcessHierarchy(true);
    setToProcessActionScriptImplicits(false);
  }

  @NotNull
  List<PsiElement> getResults() {
    return myProcessor.getResults();
  }

  @Override
  public boolean execute(@NotNull PsiElement element, @NotNull ResolveState state) {
    if (element instanceof JSFunction jsFunction) {
      if (jsFunction.isConstructor()) return true;
      if (jsFunction.isGetProperty() && !myAcceptGetter && !(myContext instanceof JSField)) return true;
      if (jsFunction.isSetProperty() && !myAcceptSetter && !(myContext instanceof JSField)) return true;
    }
    if (element instanceof JSFunction || !myOnlyFunctions && element instanceof JSField) {
      boolean currentStatic = ((JSQualifiedNamedElement)element).getJSContext() == JSContext.STATIC;
      if (currentStatic != myIsStaticContext) return true;
      if (!isRealOverride((JSAttributeListOwner)element)) return true;
      return myProcessor.execute(element, state);
    }
    return true;
  }

  private boolean isRealOverride(@NotNull JSAttributeListOwner member) {
    final JSAttributeList attributeList = member.getAttributeList();
    if (attributeList != null) {
      JSAttributeList.AccessType type = attributeList.getAccessType();
      if (type == JSAttributeList.AccessType.PRIVATE) return false;

      if (type == JSAttributeList.AccessType.PACKAGE_LOCAL &&
          ActionScriptPsiImplUtil.getNamespace(attributeList) == null &&
          !(member.getParent() instanceof JSFile)) {
        // skip included
        return ActionScriptResolveUtil.isAccessibleFromCurrentActionScriptPackage(member, myContext);
      }
    }

    return Objects.equals(myNamespace, ActionScriptPsiImplUtil.getNamespaceValue(attributeList));
  }
}
