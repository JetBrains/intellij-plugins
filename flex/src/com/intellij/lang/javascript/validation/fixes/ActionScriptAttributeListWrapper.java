// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.validation.fixes;

import com.intellij.lang.javascript.DialectDetector;
import com.intellij.lang.javascript.DialectOptionHolder;
import com.intellij.lang.javascript.JSLanguageDialect;
import com.intellij.lang.javascript.dialects.JSLanguageFeature;
import com.intellij.lang.javascript.JSElementTypes;
import com.intellij.lang.javascript.JSTokenTypes;
import com.intellij.lang.actionscript.psi.ActionScriptPsiImplUtil;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSVariable;
import com.intellij.lang.javascript.psi.ecmal4.JSAttribute;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeListOwner;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeNameValuePair;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSConditionalCompileVariableReference;
import com.intellij.lang.javascript.psi.ecmal4.impl.JSAttributeListImpl;
import com.intellij.lang.javascript.psi.impl.JSChangeUtil;
import com.intellij.lang.javascript.psi.impl.JSPsiElementFactory;
import com.intellij.lang.javascript.psi.jsdoc.JSDocComment;
import com.intellij.lang.javascript.psi.stubs.JSAttributeListStub;
import com.intellij.lang.javascript.refactoring.JSVisibilityUtil;
import com.intellij.openapi.util.Pair;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiWhiteSpace;
import com.intellij.psi.impl.source.tree.LeafPsiElement;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.util.containers.ContainerUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.StringJoiner;

/**
 * The ActionScript version of {@link JSAttributeListWrapper}.
 * It keeps namespaces and conditional compilation references, writes {@code override} first and always writes the access modifier.
 */
public class ActionScriptAttributeListWrapper extends JSAttributeListWrapper {
  private final @Nullable JSAttributeList myAttributeList;
  private @Nullable JSAttributeList.AccessType myAccessTypeOverride;
  private final Map<JSAttributeList.ModifierType, Boolean> myModifiers = new HashMap<>();

  private @Nullable String myNamespace;
  private final List<Attribute> myAdditionalAttributes = new ArrayList<>();
  private boolean myRemoveOriginalAttributes;
  private boolean myNullAccessModifier;

  public ActionScriptAttributeListWrapper(@NotNull JSAttributeListOwner attributeListOwner) {
    this(attributeListOwner.getAttributeList());
  }

  public ActionScriptAttributeListWrapper(@Nullable JSAttributeList attributeList) {
    super(attributeList);
    myAttributeList = attributeList;
  }

  private @Nullable String getConditionalCompileVariableReference() {
    if (myAttributeList == null) return null;
    JSConditionalCompileVariableReference ref = ActionScriptPsiImplUtil.getConditionalCompileVariableReference(myAttributeList);
    return ref != null ? ref.getText() : null;
  }

  @Override
  public void overrideAccessType(@NotNull JSAttributeList.AccessType accessTypeOverride) {
    myAccessTypeOverride = accessTypeOverride;
    myNamespace = null;
    myNullAccessModifier = false;
  }

  @Override
  public void overrideNamespace(@NotNull String namespace) {
    myNamespace = namespace;
    myAccessTypeOverride = null;
    myNullAccessModifier = false;
  }

  @Override
  public void removeAccessModifier() {
    myNullAccessModifier = true;
  }

  private @Nullable JSAttributeList.AccessType getAccessType() {
    if (myNullAccessModifier) return null;
    if (myAccessTypeOverride != null) return myAccessTypeOverride;
    if (myNamespace != null) return null;
    return myAttributeList != null ? myAttributeList.getExplicitAccessType() : null;
  }

  private @Nullable String getNamespace() {
    if (myNullAccessModifier) return null;
    if (myNamespace != null) return myNamespace;
    if (myAccessTypeOverride != null) return null;
    return ActionScriptPsiImplUtil.getNamespace(myAttributeList);
  }

  private boolean hasModifier(JSAttributeList.ModifierType modifierType) {
    Boolean flag = myModifiers.get(modifierType);
    if (flag != null) {
      return flag.booleanValue();
    }

    if (!(myAttributeList instanceof JSAttributeListImpl attributeListImpl)) {
      return false;
    }
    JSAttributeListStub stub = attributeListImpl.getStub();
    return stub != null ? stub.hasModifier(modifierType) : attributeListImpl.hasExplicitModifier(modifierType);
  }

  @Override
  public void overrideModifier(JSAttributeList.ModifierType modifierType, boolean exists) {
    myModifiers.put(modifierType, exists);
  }

  public void addAttribute(String name, String valueName, String value) {
    myAdditionalAttributes.add(new Attribute(name, Collections.singletonList(Pair.create(valueName, value))));
  }

  private List<Attribute> getAttributes() {
    List<Attribute> result = new ArrayList<>();
    if (myAttributeList != null && !myRemoveOriginalAttributes) {
      for (JSAttribute attribute : ActionScriptPsiImplUtil.getAttributes(myAttributeList)) {
        result.add(new Attribute(attribute.getName(), ContainerUtil.map(attribute.getValues(), ActionScriptAttributeListWrapper::toPair)));
      }
    }
    result.addAll(myAdditionalAttributes);
    return result;
  }

  private static Pair<String, String> toPair(JSAttributeNameValuePair pair) {
    return Pair.create(pair.getName(), pair.getSimpleValue());
  }

  @Override
  public String computeText(@NotNull JSAttributeListOwner targetElement,
                            @Nullable DialectOptionHolder dialectOptionHolder,
                            boolean isForNewClassMember) {
    StringBuilder result = new StringBuilder();
    for (Attribute attribute : getAttributes()) {
      appendWithSpace(result, "[");
      result.append(attribute.name);
      if (attribute.getSimpleValue() != null) {
        result.append("(\"").append(attribute.getSimpleValue()).append("\")");
      }
      else if (!attribute.nameValuePairs.isEmpty()) {
        result.append("(");
        for (int i = 0; i < attribute.nameValuePairs.size(); i++) {
          if (i > 0) {
            result.append(",");
          }
          Pair<String, String> value = attribute.nameValuePairs.get(i);
          result.append(value.first).append("=\"").append(value.second).append("\"");
        }
        result.append(")");
      }
      result.append("]");
    }

    String compileVariableReference = getConditionalCompileVariableReference();
    if (compileVariableReference != null) {
      appendWithSpace(result, compileVariableReference);
    }

    if (hasModifier(JSAttributeList.ModifierType.OVERRIDE)) {
      appendWithSpace(result, JSAttributeList.ModifierType.OVERRIDE.keyword);
    }

    JSAttributeList.AccessType accessType = getAccessType();
    if (accessType != null) {
      if (DialectDetector.hasFeature(dialectOptionHolder, JSLanguageFeature.VISIBILITY_MODIFIERS)) {
        String keyword = JSVisibilityUtil.getVisibilityKeyword(accessType);
        if (!StringUtil.isEmpty(keyword)) {
          appendWithSpace(result, keyword);
        }
      }
    }
    else {
      String namespace = getNamespace();
      if (namespace != null) {
        appendWithSpace(result, namespace);
      }
    }

    for (JSAttributeList.ModifierType modifier : MODIFIERS) {
      if (modifier != JSAttributeList.ModifierType.OVERRIDE && hasModifier(modifier)) {
        appendWithSpace(result, modifier.keyword);
      }
    }
    return result.toString();
  }

  @Override
  public void removeOriginalAttributes() {
    myRemoveOriginalAttributes = true;
  }

  @Override
  public void applyTo(@NotNull JSAttributeListOwner targetElement) {
    applyTo(targetElement, false);
  }

  @Override
  public void applyTo(@NotNull JSAttributeListOwner targetElement, boolean isForNewClassMember) {
    JSAttributeList attributeList = targetElement.getAttributeList();
    JSLanguageDialect languageDialect = DialectDetector.languageDialectOfElement(targetElement);
    DialectOptionHolder dialectOptionHolder = languageDialect != null ? languageDialect.getOptionHolder() : null;
    String text = computeText(targetElement, dialectOptionHolder, isForNewClassMember);
    if (targetElement instanceof JSVariable && targetElement.getParent() instanceof JSAttributeListOwner) {
      targetElement = (JSAttributeListOwner)targetElement.getParent();
    }

    if (!text.isEmpty()) {
      String functionStr = " function ";
      if (attributeList != null && attributeList.hasModifier(JSAttributeList.ModifierType.GET)) {
        functionStr += "get ";
      }
      if (attributeList != null && attributeList.hasModifier(JSAttributeList.ModifierType.SET)) {
        functionStr += "set ";
      }

      JSAttributeList newAttributeList = createAttributeList(targetElement, text, functionStr);

      PsiElement insertBefore;
      if (attributeList == null) {
        JSDocComment docComment = PsiTreeUtil.getChildOfType(targetElement, JSDocComment.class);
        insertBefore = docComment != null ? docComment.getNextSibling() : targetElement.getFirstChild();
      }
      else if (attributeList.getFirstChild() == null) {
        insertBefore = attributeList.getNextSibling();
        attributeList.delete();
      }
      else {
        PsiElement nextSibling = attributeList.getNextSibling();
        while (nextSibling instanceof PsiWhiteSpace) {
          nextSibling = nextSibling.getNextSibling();
        }
        insertBefore = nextSibling;
        targetElement.deleteChildRange(attributeList, insertBefore.getPrevSibling());
      }

      PsiElement nextSibling = newAttributeList.getNextSibling();
      targetElement.addRangeBefore(newAttributeList, nextSibling instanceof PsiWhiteSpace ? nextSibling : newAttributeList, insertBefore);
    }
    else if (attributeList != null && attributeList.getNode().getChildren(null).length != 0) {
      PsiElement firstChild = attributeList.getFirstChild();
      PsiElement lastChild = attributeList.getLastChild();
      boolean hasGet = attributeList.hasModifier(JSAttributeList.ModifierType.GET);
      boolean hasSet = attributeList.hasModifier(JSAttributeList.ModifierType.SET);

      JSAttributeList newAttributeList = null;
      if (hasGet || hasSet) {
        StringJoiner str = new StringJoiner(" ", "", " ");
        if (hasGet) str.add("get");
        if (hasSet) str.add("set");
        newAttributeList = createAttributeList(targetElement, str.toString(), "");
      }

      if (newAttributeList == null) {
        newAttributeList =
          (JSAttributeList)JSChangeUtil.createCompositeElementWithDummyHolder(attributeList, JSElementTypes.ATTRIBUTE_LIST).getPsi();
      }

      if (newAttributeList != null) {
        PsiElement nextSibling = newAttributeList.getNextSibling();
        targetElement.addRangeBefore(newAttributeList, nextSibling instanceof PsiWhiteSpace ? nextSibling : newAttributeList, attributeList);
      }

      if (firstChild != null) {
        if (lastChild instanceof LeafPsiElement && ((LeafPsiElement)lastChild).getElementType() == JSTokenTypes.SHARP) {
          targetElement.deleteChildRange(attributeList, attributeList);
        }
        else {
          targetElement.deleteChildRange(attributeList, attributeList.getNextSibling());
        }
      }
    }
  }

  private static @NotNull JSAttributeList createAttributeList(@NotNull JSAttributeListOwner targetElement,
                                                              String text,
                                                              String classFunctionPrefix) {
    JSAttributeListOwner dummyDeclaration;
    if (targetElement instanceof JSClass) {
      dummyDeclaration = JSPsiElementFactory.createJSClass(text + " class dummy {}", targetElement);
    }
    else {
      dummyDeclaration = ActionScriptCreateMembersUtil.createClassMemberPsiFromText(
        targetElement.getProject(), text + classFunctionPrefix + "dummy(){ }", JSFunction.class);
    }
    return Objects.requireNonNull(Objects.requireNonNull(dummyDeclaration).getAttributeList());
  }

  private static void appendWithSpace(StringBuilder s, String text) {
    if (!s.isEmpty()) s.append(" ");
    s.append(text);
  }

  private static final class Attribute {
    final String name;
    final List<Pair<String, String>> nameValuePairs;

    @Nullable String getSimpleValue() {
      return nameValuePairs.size() == 1 && nameValuePairs.get(0).first == null ? nameValuePairs.get(0).second : null;
    }

    Attribute(String name, List<Pair<String, String>> nameValuePairs) {
      this.name = name;
      this.nameValuePairs = Collections.unmodifiableList(nameValuePairs);
    }
  }
}
