package com.intellij.lang.javascript.validation;

import com.intellij.lang.javascript.JSElementTypes;
import com.intellij.lang.javascript.dialects.JSDialectSpecificHandlersFactory;
import com.intellij.lang.javascript.psi.JSExpressionCodeFragment;
import com.intellij.lang.javascript.psi.JSExpressionStatement;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSFunctionExpression;
import com.intellij.lang.javascript.psi.JSParameter;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.JSVariable;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSImportStatement;
import com.intellij.lang.javascript.psi.ecmal4.JSNamespaceDeclaration;
import com.intellij.lang.javascript.psi.ecmal4.JSQualifiedNamedElement;
import com.intellij.lang.javascript.psi.ecmal4.JSReferenceListMember;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.openapi.util.Couple;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.psi.PsiElement;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.psi.xml.XmlAttributeValue;
import org.jetbrains.annotations.ApiStatus;

import java.util.Arrays;
import java.util.Collection;

public final class UnusedImportsUtil {
  @ApiStatus.Internal
  public static final Collection<? extends Class<? extends JSQualifiedNamedElement>> REFERENCED_ELEMENTS_CLASSES =
    Arrays.asList(JSClass.class, JSNamespaceDeclaration.class, JSFunction.class, JSVariable.class);
  // in Flex 3 for some reason fqn reference to function or variable does not require explicit import statement
  private static final Collection<? extends Class<? extends JSQualifiedNamedElement>> QUALIFIED_REFERENCE_NEEDS_IMPORT =
    Arrays.asList(JSClass.class, JSNamespaceDeclaration.class);

  @ApiStatus.Internal
  public static boolean isInstance(PsiElement element, Collection<? extends Class<?>> classes) {
      for (Class<?> clazz : classes) {
        if (clazz.isInstance(element)) {
          return true;
        }
      }
      return false;
    }

  public static boolean isSomeNodeThatShouldNotHaveImportsWhenQualified(JSReferenceExpression expression, PsiElement element) {
    if (expression.getContainingFile() instanceof JSExpressionCodeFragment) return true;
    Couple<Boolean> pair = getReplaceStatus(expression, element);
    return !pair.first;
  }

  @ApiStatus.Internal
  public static Couple<Boolean> getReplaceStatus(JSReferenceExpression node) {
    return getReplaceStatus(node, null);
  }

  /**
   * @return Pair(needsimportstatement,canbereplaced)
   */
  private static Couple<Boolean> getReplaceStatus(JSReferenceExpression node, PsiElement resolve) {
    PsiElement parent = node.getParent();
    if (parent instanceof JSImportStatement) {
      return Couple.of(false, false);
    }

    if (resolve == null)
      resolve = JSDialectSpecificHandlersFactory.forElement(node).getClassResolver().findClassByQName(node.getText(), node);
    if (parent instanceof JSExpressionStatement && !(resolve instanceof JSNamespaceDeclaration)) {
      return Couple.of(false, false);
    }

    // implicit parameter of anonymous event listener
    if (parent instanceof JSParameter) {
      JSFunction funcExpr = PsiTreeUtil.getParentOfType(node, JSFunction.class);
      if (funcExpr instanceof JSFunctionExpression && ActionScriptResolveUtil.isAnonymousEventHandler((JSFunctionExpression)funcExpr)) {
        return Couple.of(false, false);
      }
    }

    if (parent instanceof JSReferenceListMember) {
      PsiElement listRef = parent.getParent();
      if (JSElementTypes.EXTENDS_LISTS.contains(listRef.getNode().getElementType())) {
        if (listRef.getParent() instanceof JSClass) {
          String className = ((JSClass)listRef.getParent()).getName();
          if (StringUtil.isNotEmpty(className) && className.equals(node.getReferencedName())) {
            return Couple.of(true, false);
          }
        }
      }

      // part of implements list of mxml component
      if (listRef.getNode().getElementType() == JSElementTypes.IMPLEMENTS_LIST) {
        if (node.getContainingFile().getContext() instanceof XmlAttributeValue) {
          return Couple.of(false, false);
        }
      }
    }

    PsiElement element = resolve;
    if (element == null || !isInstance(element, REFERENCED_ELEMENTS_CLASSES)) {
      return Couple.of(false, false);
    }

    JSClass clazz = JSResolveUtil.getClassOfContext(node);
    boolean canBeReplaced = clazz == null || !StringUtil.getShortName(node.getText()).equals(clazz.getName()) || clazz == resolve;
    return Couple.of(isInstance(element, QUALIFIED_REFERENCE_NEEDS_IMPORT), canBeReplaced);
  }
}
