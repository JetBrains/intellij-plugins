package com.intellij.lang.javascript.psi.ecmal4.impl;


import com.intellij.lang.ASTNode;
import com.intellij.lang.Language;
import com.intellij.lang.actionscript.ActionScriptElementTypes;
import com.intellij.lang.javascript.JSElementTypes;
import com.intellij.lang.javascript.JSTokenTypes;
import com.intellij.lang.javascript.flex.ActionScriptPsiExtensions;
import com.intellij.lang.javascript.flex.FlexSupportLoader;
import com.intellij.lang.javascript.psi.JSElement;
import com.intellij.lang.javascript.psi.JSElementType;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.StubSafe;
import com.intellij.lang.javascript.psi.ecma6.ES6Decorator;
import com.intellij.lang.javascript.psi.ecmal4.JSAttribute;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSConditionalCompileVariableReference;
import com.intellij.lang.javascript.psi.ecmal4.JSNamespaceDeclaration;
import com.intellij.lang.javascript.psi.impl.JSChangeUtil;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.stubs.JSAttributeListStub;
import com.intellij.lang.javascript.psi.stubs.impl.ActionScriptAttributeListStubImpl;
import com.intellij.openapi.project.IndexNotReadyException;
import com.intellij.openapi.util.Key;
import com.intellij.openapi.util.UserDataCache;
import com.intellij.psi.PsiElement;
import com.intellij.psi.util.CachedValue;
import com.intellij.psi.util.CachedValueProvider;
import com.intellij.psi.util.CachedValuesManager;
import com.intellij.util.ArrayFactory;
import com.intellij.util.ArrayUtil;
import com.intellij.util.IncorrectOperationException;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

@SuppressWarnings("SynchronizeOnThis")
public final class ActionScriptAttributeListImpl extends JSAttributeListImpl {

  /**
   * Returns ActionScript for the elements of decompiled SWF files too. The language of such a file is not a JavaScript dialect.
   */
  @Override
  public @NotNull Language getLanguage() {
    return FlexSupportLoader.ECMA_SCRIPT_L4;
  }

  /**
   * Returns the explicit access type, or the implicit one.
   * An ActionScript declaration without an access modifier is internal, except a member of an interface.
   */
  @Override
  public @NotNull AccessType getAccessType() {
    AccessType explicitAccessType = getExplicitAccessType();
    if (explicitAccessType != null) return explicitAccessType;
    PsiElement owner = getContext();
    PsiElement ownerContext = owner == null ? null : owner.getContext();
    return ownerContext instanceof JSClass jsClass && jsClass.isInterface() ? AccessType.PUBLIC : AccessType.PACKAGE_LOCAL;
  }

  public static final String UNKNOWN_NAMESPACE = "-\"-";

  private static final ArrayFactory<JSAttribute> ATTRIBUTE_ARRAY_FACTORY =
    count -> count == 0 ? JSAttribute.EMPTY_ARRAY : new JSAttribute[count];

  private volatile JSAttribute[] myAttributes;

  private volatile Map<String, Object> myNameToAttributesMap;

  public ActionScriptAttributeListImpl(ASTNode node) {
    super(node);
  }

  public ActionScriptAttributeListImpl(@NotNull JSAttributeListStub stub,
                                       @NotNull JSElementType<JSAttributeList> elementType) {
    super(stub, elementType);
  }

  private static final Key<CachedValue<String>> ourCachedResolvedNsKey = Key.create("ourCachedResolvedNs");

  private static final UserDataCache<CachedValue<String>, JSElement, Object> ourCachedOpenedNsesCache =
    new UserDataCache<>() {

      @Override
      protected CachedValue<String> compute(final JSElement jsElement, Object p) {
        return CachedValuesManager.getManager(jsElement.getProject()).createCachedValue(
          () -> new CachedValueProvider.Result<>(ActionScriptPsiExtensions.getInstance().calcNamespaceReference(jsElement),
                                                 jsElement.getContainingFile()), false);
      }
    };

  public JSConditionalCompileVariableReference getConditionalCompileVariableReference() {
    final ActionScriptAttributeListStubImpl stub = getActionScriptStub();
    if (stub != null && !stub.hasConditionalCompilerVariable()) return null;
    final ASTNode conditionalCompileVarRef = getNode().findChildByType(ActionScriptElementTypes.CONDITIONAL_COMPILE_VARIABLE_REFERENCE);
    return conditionalCompileVarRef != null ? (JSConditionalCompileVariableReference) conditionalCompileVarRef.getPsi() : null;
  }


  @Override
  public PsiElement add(@NotNull PsiElement element) throws IncorrectOperationException {
    if (element.getNode().getElementType() == JSTokenTypes.OVERRIDE_KEYWORD) {
      return JSChangeUtil.doDoAddBefore(this, element, getFirstChild());
    }
    return super.add(element);
  }

  @Override
  public JSAttribute @NotNull [] getAttributes() {
    if (myAttributes == null) {
      synchronized (this) {
        if (myAttributes == null) {
          // TODO: get attrs from include!
          myAttributes = getStubOrPsiChildren(JSElementTypes.ATTRIBUTE, ATTRIBUTE_ARRAY_FACTORY);
        }
      }
    }
    return myAttributes;

  }

  @Override
  public JSAttribute @NotNull [] getAttributesByName(final @NotNull String name) {
    initAttributes();
    Object o = myNameToAttributesMap.get(name);
    if (o == null) return JSAttribute.EMPTY_ARRAY;
    if (o instanceof JSAttribute) return new JSAttribute[] {(JSAttribute) o};

    return (JSAttribute[]) o;
  }

  @StubSafe
  private void initAttributes() {
    if (myNameToAttributesMap == null) {
      synchronized (this) {
        if(myNameToAttributesMap == null) {
          Map<String, Object> map = null;

          for(JSAttribute attr:getAttributes()) {
            String name = attr.getName();
            if (name == null) continue;
            if (map != null) {
              Object o = map.get(name);
              if (o == null) map.put(name, attr);
              else if (o instanceof JSAttribute) {
                map.put(name, new JSAttribute[] { (JSAttribute) o , attr});
              } else {
                map.put(name, ArrayUtil.append((JSAttribute[]) o, attr, JSAttribute.class));
              }
            } else {
              map = new HashMap<>();
              map.put(name, attr);
            }
          }

          if (map == null) map = Collections.emptyMap();
          myNameToAttributesMap = map;
        }
      }
    }
  }

  @Override
  public JSAttribute findAttributeByName(@NotNull String name) {
    initAttributes();
    Object o = myNameToAttributesMap.get(name);
    if (o == null) return null;
    if (o instanceof JSAttribute) return (JSAttribute) o;

    return ((JSAttribute[]) o)[0];
  }

  public @Nullable String getNamespace() {
    final ActionScriptAttributeListStubImpl attributeListStub = getActionScriptStub();
    if (attributeListStub != null) return attributeListStub.getNamespace();
    final JSReferenceExpression namespaceElement = getNamespaceElement();
    return namespaceElement != null ? namespaceElement.getText():null;
  }

  public JSReferenceExpression getNamespaceElement() {
    final ASTNode node = getNode().findChildByType(JSElementTypes.REFERENCE_EXPRESSION);
    return node != null ? (JSReferenceExpression)node.getPsi() : null;
  }

  @Override
  public boolean hasModifier(final @NotNull ModifierType modifier) {
    final JSAttributeListStub stub = getGreenStub();
    if (stub != null) return stub.hasModifier(modifier);
    if (hasExplicitModifier(modifier)) return true;

    PsiElement parent;
    if (modifier == ModifierType.STATIC && (parent = getParent()) instanceof JSNamespaceDeclaration) {
      PsiElement grandParent = ActionScriptResolveUtil.findParent(parent);
      return grandParent instanceof JSClass;
    }
    return false;
  }

  public String resolveNamespaceValue() {
    String ns = tryResolveNamespaceValueFromStub();
    if (ns != null) return ns;
    try {
      return ourCachedOpenedNsesCache.get(ourCachedResolvedNsKey, this, null).getValue();
    } catch (IndexNotReadyException ex) {
      return getNamespace();
    }
  }

  @Override
  public ES6Decorator @NotNull [] getDecorators() {
    return ES6Decorator.EMPTY_ARRAY;
  }

  public @Nullable String tryResolveNamespaceValueFromStub() {
    ActionScriptAttributeListStubImpl stub = getActionScriptStub();
    if (stub != null) {
      String resolvedNamespace = stub.getResolvedNamespace();
      if (!UNKNOWN_NAMESPACE.equals(resolvedNamespace) ) {
        return resolvedNamespace;
      }
    }
    return null;
  }



  @Override
  public void clearCaches() {
    super.clearCaches();
    myNameToAttributesMap = null;
    myAttributes = null;
  }

  @Override
  protected Object clone() {
    ActionScriptAttributeListImpl attrList = (ActionScriptAttributeListImpl)super.clone();
    attrList.myNameToAttributesMap = null;
    attrList.myAttributes = null;
    return attrList;
  }

  private @Nullable ActionScriptAttributeListStubImpl getActionScriptStub() {
    return (ActionScriptAttributeListStubImpl)getGreenStub();
  }
}
