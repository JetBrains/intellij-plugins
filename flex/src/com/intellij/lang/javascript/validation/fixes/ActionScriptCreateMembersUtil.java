// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.validation.fixes;

import com.intellij.codeInsight.FileModificationService;
import com.intellij.lang.ASTNode;
import com.intellij.lang.actionscript.psi.ActionScriptPsiImplUtil;
import com.intellij.lang.javascript.DialectDetector;
import com.intellij.lang.javascript.DialectOptionHolder;
import com.intellij.lang.javascript.JSTokenTypes;
import com.intellij.lang.javascript.dialects.JSLanguageFeature;
import com.intellij.lang.javascript.flex.FlexSupportLoader;
import com.intellij.lang.javascript.flex.ImportUtils;
import com.intellij.lang.javascript.flex.XmlBackedJSClassImpl;
import com.intellij.lang.javascript.generation.ActionScriptBaseCreateMembersFix;
import com.intellij.lang.javascript.psi.JSElement;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSType;
import com.intellij.lang.javascript.psi.JSVariable;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeListOwner;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.impl.JSChangeUtil;
import com.intellij.lang.javascript.psi.resolve.JSImportHandlingUtil;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Pair;
import com.intellij.openapi.util.Ref;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.psi.PsiComment;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiWhiteSpace;
import com.intellij.psi.codeStyle.CodeStyleManager;
import com.intellij.psi.impl.source.tree.injected.InjectedLanguageUtil;
import com.intellij.psi.xml.XmlFile;
import com.intellij.util.IncorrectOperationException;
import com.intellij.util.ObjectUtils;
import com.intellij.util.containers.MultiMap;
import org.jetbrains.annotations.NonNls;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.function.Consumer;

/**
 * Creates and adds ActionScript class members.
 * The JavaScript versions in {@link JSChangeUtil} and {@link BaseCreateMembersFix} do not find ActionScript members.
 * The ActionScript subclasses of {@link BaseCreateMembersFix} call these methods.
 */
public final class ActionScriptCreateMembersUtil {
  private ActionScriptCreateMembersUtil() {
  }

  public static @Nullable ASTNode createClassMemberFromText(@NotNull Project project, @NonNls @NotNull String text) {
    PsiElement clazz = JSChangeUtil.createJSContentFromText(project, "class Foo {" + text + "}", FlexSupportLoader.ECMA_SCRIPT_L4)
      .getFirstChild();
    if (!(clazz instanceof JSClass)) return null;
    ASTNode lBrace = clazz.getNode().findChildByType(JSTokenTypes.LBRACE);
    if (lBrace == null) return null;
    for (ASTNode node = lBrace.getTreeNext(); node != null; node = node.getTreeNext()) {
      PsiElement psi = node.getPsi();
      if (psi instanceof JSElement && !(psi instanceof PsiComment)) return node;
    }
    return null;
  }

  public static @Nullable <T> T createClassMemberPsiFromText(@NotNull Project project,
                                                             @NonNls @NotNull String text,
                                                             @NotNull Class<T> clazz) {
    ASTNode node = createClassMemberFromText(project, text);
    return node == null ? null : ObjectUtils.tryCast(node.getPsi(), clazz);
  }

  /**
   * The ActionScript version of {@link com.intellij.lang.javascript.refactoring.JSChangeVisibilityUtil#setVisibility}.
   */
  public static void setVisibility(@NotNull JSAttributeListOwner element, @NotNull JSAttributeList.AccessType visibility) {
    if (element.isPhysical()) {
      ApplicationManager.getApplication().assertWriteAccessAllowed();
      if (!FileModificationService.getInstance().preparePsiElementForWrite(element)) return;
    }
    ActionScriptAttributeListWrapper wrapper = new ActionScriptAttributeListWrapper(element);
    wrapper.overrideAccessType(visibility);
    wrapper.applyTo(element, true);
  }

  public static @Nullable PsiElement addOneMethodToClass(@NotNull PsiElement clazz,
                                                         @NotNull Project project,
                                                         @Nullable String functionText,
                                                         @Nullable PsiElement anchor) throws IncorrectOperationException {
    if (functionText != null && !functionText.isEmpty()) {
      ASTNode node = createClassMemberFromText(project, functionText);
      if (node == null) return anchor;
      PsiElement element = node.getPsi();

      if (anchor != null && anchor.isValid() && (!(anchor instanceof PsiWhiteSpace) || isNotSurroundedCDATA(anchor))) {
        PsiElement newAnchor = anchor.getParent().addAfter(element, anchor);
        CodeStyleManager.getInstance(project).reformatNewlyAddedElement(newAnchor.getParent().getNode(), newAnchor.getNode());
        return newAnchor;
      }

      anchor = clazz.add(element);
    }
    return anchor;
  }

  private static boolean isNotSurroundedCDATA(@NotNull PsiElement anchor) {
    String anchorText = anchor.getText();
    return !anchorText.contains("<![CDATA[") && !anchorText.contains("]]>");
  }

  /**
   * Finds the element to insert the new members after.
   * In an MXML file, the new members go to the end of the first script tag.
   */
  public static @Nullable PsiElement evalAnchor(@Nullable PsiElement jsClass, @Nullable Editor editor, @NotNull PsiFile file) {
    if (editor == null) return null;

    if (file instanceof XmlFile && jsClass instanceof XmlBackedJSClassImpl) {
      file = ((XmlBackedJSClassImpl)jsClass).createOrGetFirstScriptTag();
      editor = InjectedLanguageUtil.getInjectedEditorForInjectedFile(editor, file);
      PsiElement lastChild = file.getLastChild();
      PsiElement element = lastChild == null ? null : lastChild.getPrevSibling();
      if (element != null) {
        return element;
      }
    }

    return BaseCreateMembersFix.findAnchor(jsClass, file, editor.getCaretModel().getOffset());
  }

  public static String getAttributeListText(@NotNull JSElement fun,
                                            @Nullable MultiMap<String, String> types,
                                            @Nullable PsiElement jsClass,
                                            @NotNull Ref<PsiElement> anchor,
                                            @NotNull Consumer<? super JSAttributeListWrapper> adjuster) {
    if (!(fun instanceof JSAttributeListOwner)) return "";
    JSAttributeList attributeList = ((JSAttributeListOwner)fun).getAttributeList();

    ActionScriptAttributeListWrapper attributeListWrapper = new ActionScriptAttributeListWrapper(attributeList);
    String namespace = attributeList != null ? ActionScriptPsiImplUtil.getNamespaceValue(attributeList) : null;

    if (namespace != null) {
      PsiElement context = anchor.get() != null ? anchor.get() : jsClass;
      String namespaceId = context != null ? ActionScriptBaseCreateMembersFix.calcNamespaceId(attributeList, namespace, context) : null;
      namespaceId = importType(namespaceId, fun, types, anchor, jsClass);
      if (namespaceId != null) {
        attributeListWrapper.overrideNamespace(namespaceId);
      }
    }

    adjuster.accept(attributeListWrapper);
    return attributeListWrapper.computeText((JSAttributeListOwner)fun, jsClass != null ? DialectDetector.dialectOfElement(jsClass) : null, true);
  }

  public static @Nullable String getTypeString(@Nullable JSType type,
                                               @NotNull JSElement fun,
                                               @Nullable MultiMap<String, String> types,
                                               @Nullable PsiElement jsClass,
                                               @NotNull Ref<PsiElement> anchor) {
    if (type == null || jsClass == null) return null;
    DialectOptionHolder holder = DialectDetector.dialectOfElement(jsClass);
    if (holder == null || !holder.hasFeature(JSLanguageFeature.TYPES)) return null;

    String resolvedTypeText = importType(type.getTypeText(JSType.TypeTextFormat.CODE), fun, types, anchor, jsClass);
    return StringUtil.isEmpty(resolvedTypeText) ? null : resolvedTypeText;
  }

  /**
   * Imports the type if necessary and returns the text to use for the type.
   * The import can change the anchor.
   */
  public static @Nullable String importType(@Nullable String s,
                                            @NotNull JSElement fun,
                                            @Nullable MultiMap<String, String> types,
                                            @NotNull Ref<PsiElement> anchor,
                                            @Nullable PsiElement jsClass) {
    if (s == null) return null;
    if (!(fun instanceof JSFunction || fun instanceof JSVariable)) return s;

    String resolvedTypeName = JSImportHandlingUtil.resolveTypeName(s, fun);
    if (StringUtil.isEmpty(resolvedTypeName)) {
      return s;
    }

    boolean allowShorten;
    if (types == null) {
      allowShorten = true;
    }
    else {
      Collection<String> fullNames = types.get(JSResolveUtil.getShortTypeName(s, false));
      allowShorten = fullNames.isEmpty() || fullNames.size() == 1 && fullNames.iterator().next().equals(resolvedTypeName);
    }

    PsiElement context = anchor.get() != null ? anchor.get() : jsClass;
    if (context == null) return s;
    Pair<String, PsiElement> importResult = ImportUtils.importAndShortenReference(resolvedTypeName, context, true, allowShorten);
    if (anchor.get() != null) anchor.set(importResult.second);
    return JSResolveUtil.getQualifiedTypeName(importResult.first);
  }
}
