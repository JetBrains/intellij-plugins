// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.actionscript.psi.impl;

import com.intellij.lang.Language;
import com.intellij.lang.javascript.flex.FlexSupportLoader;
import com.intellij.lang.javascript.index.JavaScriptIndexSupport;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSPackageStatement;
import com.intellij.lang.javascript.psi.ecmal4.XmlBackedJSClass;
import com.intellij.lang.javascript.psi.ecmal4.XmlBackedJSClassFactory;
import com.intellij.lang.javascript.psi.ecmal4.XmlBackedJSClassProvider;
import com.intellij.lang.javascript.psi.impl.JSFileImpl;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.ActionScriptScopeNamesCache;
import com.intellij.psi.FileViewProvider;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.ResolveState;
import com.intellij.psi.scope.PsiScopeProcessor;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.psi.xml.XmlFile;
import com.intellij.psi.xml.XmlTag;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import static com.intellij.lang.javascript.index.JSIndexedFileContentKt.JSIndexedFileContent;

public class ActionScriptFileImpl extends JSFileImpl {
  public ActionScriptFileImpl(@NotNull FileViewProvider fileViewProvider, @NotNull Language language) {
    super(fileViewProvider, language);
  }

  @Override
  public boolean processDeclarations(final @NotNull PsiScopeProcessor processor,
                                     final @NotNull ResolveState state,
                                     @Nullable PsiElement lastParent,
                                     @NotNull PsiElement place) {
    boolean areNotRequestedForMembersProcessing = !Boolean.TRUE.equals(state.get(XmlBackedJSClass.PROCESS_XML_BACKED_CLASS_MEMBERS_HINT));
    if (areNotRequestedForMembersProcessing && ActionScriptResolveUtil.weShouldSkipResolveBecauseOfImplicitClass(this)) {
      return lastParent == null || processXmlBackedClassOfContext(processor, place);
    }

    if (areNotRequestedForMembersProcessing) {
      processor.handleEvent(PsiScopeProcessor.Event.SET_DECLARATION_HOLDER, this);
    }
    if (!equals(place.getContainingFile()) &&
        !JavaScriptIndexSupport.getInstance().isAcceptableFile(JSIndexedFileContent(this))) {
      return true;
    }
    if (!ActionScriptScopeNamesCache.processDeclarationsInScope(this, processor, state, lastParent, place)) return false;

    if (lastParent == null) return true;

    if (!(lastParent instanceof JSPackageStatement)) {
      if (!ActionScriptResolveUtil.tryResolveImports(processor, this, place)) return false;
    }

    return ActionScriptResolveUtil.processGlobalActionScriptThings(processor, state, place, this);
  }

  /**
   * Processes the declarations of the XML-backed class that owns the injection host tag.
   *
   * @return false if the tree walk must stop
   */
  private boolean processXmlBackedClassOfContext(@NotNull PsiScopeProcessor processor, @NotNull PsiElement place) {
    PsiElement context = getContext();
    XmlTag tag = context == null ? null : PsiTreeUtil.getParentOfType(context, XmlTag.class);
    while (tag != null) {
      for (XmlBackedJSClassProvider provider : XmlBackedJSClassProvider.EP_NAME.getExtensionList()) {
        if (provider.canCreateClassFromTag(tag)) {
          XmlBackedJSClass clazz = XmlBackedJSClassFactory.getInstance().getXmlBackedClass(tag);
          if (clazz.processOuterDeclarations(processor)) {
            clazz.processDeclarations(processor, ResolveState.initial(), clazz, place);
          }
          return false;
        }
      }
      tag = PsiTreeUtil.getParentOfType(tag, XmlTag.class);
    }
    PsiFile contextFile = context == null ? null : context.getContainingFile();
    if (contextFile instanceof XmlFile xmlFile && FlexSupportLoader.isFlexMxmFile(xmlFile)) {
      JSClass clazz = XmlBackedJSClassFactory.getXmlBackedClass(xmlFile);
      if (clazz != null) {
        clazz.processDeclarations(processor, ResolveState.initial(), clazz, place);
      }
      return false;
    }
    return true;
  }
}
