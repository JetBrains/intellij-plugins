package com.intellij.lang.javascript.psi.impl;

import com.intellij.lang.javascript.dialects.JSDialectSpecificHandlersFactory;
import com.intellij.lang.javascript.flex.FlexSupportLoader;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.JSClassResolver;
import com.intellij.openapi.project.DumbService;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Condition;
import com.intellij.openapi.util.Conditions;
import com.intellij.psi.PsiElement;
import com.intellij.psi.search.GlobalSearchScope;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class PublicInheritorFilter implements Condition<JSClass> {

  private final @NotNull Project myProject;
  private final @NotNull String mySuperClassName;
  private final boolean myStrict;
  private final boolean myCaching;
  private @Nullable GlobalSearchScope myScope;

  private Condition<JSClass> myCondition;

  public PublicInheritorFilter(@NotNull Project project, @NotNull String superClassName, @Nullable GlobalSearchScope scope, boolean strict) {
    this(project, superClassName, scope, strict, true);
  }

  public PublicInheritorFilter(@NotNull Project project,
                               @NotNull String superClassName,
                               @Nullable GlobalSearchScope scope,
                               boolean strict,
                               boolean caching) {
    myProject = project;
    mySuperClassName = superClassName;
    myStrict = strict;
    myCaching = caching;
    setScope(scope);
  }

  private synchronized Condition<JSClass> getCondition() {
    if (DumbService.getInstance(myProject).isDumb() || myScope == null) {
      return Conditions.alwaysFalse();
    }

    if (myCondition == null) {
      final JSClassResolver resolver = JSDialectSpecificHandlersFactory.forLanguage(FlexSupportLoader.ECMA_SCRIPT_L4).getClassResolver();
      final PsiElement superClass = resolver.findClassByQName(mySuperClassName, myScope);

      if (superClass instanceof JSClass) {
        final Condition<JSClass> condition = jsClass -> {
          final JSAttributeList attributeList = jsClass.getAttributeList();
          return attributeList != null &&
                 attributeList.getAccessType() == JSAttributeList.AccessType.PUBLIC &&
                 ActionScriptResolveUtil.isParentClass(jsClass, (JSClass)superClass, myStrict, myScope);
        };
        myCondition = myCaching ? Conditions.cached(condition) : condition;
      }
      else {
        myCondition = Conditions.alwaysFalse();
      }
    }
    return myCondition;
  }

  public synchronized void setScope(@Nullable GlobalSearchScope scope) {
    myScope = scope;
    myCondition = null;
  }

  @Override
  public boolean value(JSClass jsClass) {
    return getCondition().value(jsClass);
  }
}
