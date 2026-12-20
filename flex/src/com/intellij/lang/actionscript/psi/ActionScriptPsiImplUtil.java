package com.intellij.lang.actionscript.psi;

import com.intellij.lang.ASTNode;
import com.intellij.lang.javascript.JSElementTypes;
import com.intellij.lang.javascript.JSExtendedLanguagesTokenSetProvider;
import com.intellij.lang.javascript.JSTokenTypes;
import com.intellij.lang.javascript.documentation.JSDocumentationUtils;
import com.intellij.lang.javascript.psi.JSElement;
import com.intellij.lang.javascript.psi.JSFile;
import com.intellij.lang.javascript.psi.JSNamedElement;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.StubUnsafe;
import com.intellij.lang.javascript.psi.ecmal4.JSAttribute;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeListOwner;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSConditionalCompileVariableReference;
import com.intellij.lang.javascript.psi.ecmal4.JSPackageStatement;
import com.intellij.lang.javascript.psi.ecmal4.JSQualifiedNamedElement;
import com.intellij.lang.javascript.psi.ecmal4.impl.ActionScriptAttributeListImpl;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.util.JSStubBasedPsiTreeUtil;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.impl.source.PsiFileImpl;
import com.intellij.psi.tree.TokenSet;
import com.intellij.util.IncorrectOperationException;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * See com.intellij.javascript.flex.resolve.ActionScriptFlexPsiImplUtil
 */
public final class ActionScriptPsiImplUtil {

  private static final TokenSet ourTypeFilter =
    TokenSet.orSet(TokenSet.create(JSElementTypes.REFERENCE_EXPRESSION), JSDocumentationUtils.ourPrimitiveTypeFilter);

  public static @Nullable PsiElement getTypeElementFromDeclaration(JSElement element) {
    final ASTNode myNode = element.getNode();
    final ASTNode node = myNode.findChildByType(JSTokenTypes.COLON);
    if (node != null) {
      ASTNode typeNode = myNode.findChildByType(ourTypeFilter, node);
      return typeNode != null ? typeNode.getPsi() : null;
    }

    return null;
  }

  public static boolean isDeprecatedFromAttribute(@NotNull JSAttributeListOwner owner) {
    JSAttributeList attributeList = owner.getAttributeList();

    if (attributeList != null) {
      JSAttribute deprecatedAttr = attributeList.findAttributeByName("Deprecated");
      if (deprecatedAttr != null) {
        return true;
      }
    }
    return false;
  }

  public static void updateFileName(JSQualifiedNamedElement jsClassBase, final String newName, final String oldName) throws
                                                                                                                     IncorrectOperationException {
    final PsiFile containingFile = jsClassBase.getContainingFile();

    if (containingFile.getContext() == null) {
      final VirtualFile virtualFile = containingFile.getVirtualFile();

      if (virtualFile != null && virtualFile.getNameWithoutExtension().equals(oldName)) {
        final String s = containingFile.getName();
        containingFile.setName(newName + "." + s.substring(s.lastIndexOf('.') + 1));
      }
    }
  }

  public static @Nullable String getNamespace(@Nullable JSAttributeList attributeList) {
    return attributeList instanceof ActionScriptAttributeListImpl ? ((ActionScriptAttributeListImpl)attributeList).getNamespace() : null;
  }

  @StubUnsafe
  public static @Nullable JSConditionalCompileVariableReference getConditionalCompileVariableReference(@Nullable JSAttributeList attributeList) {
    return attributeList instanceof ActionScriptAttributeListImpl
           ? ((ActionScriptAttributeListImpl)attributeList).getConditionalCompileVariableReference()
           : null;
  }

  public static @Nullable JSReferenceExpression getNamespaceElement(@Nullable JSAttributeList attributeList) {
    return attributeList instanceof ActionScriptAttributeListImpl
           ? ((ActionScriptAttributeListImpl)attributeList).getNamespaceElement()
           : null;
  }

  public static @Nullable String resolveNamespaceValue(@Nullable JSAttributeList attributeList) {
    return attributeList instanceof ActionScriptAttributeListImpl
           ? ((ActionScriptAttributeListImpl)attributeList).resolveNamespaceValue()
           : null;
  }


  public static @Nullable String getNamespaceValue(JSAttributeList attributeList) {
    if (attributeList == null) return null;
    final String namespace_id = getNamespace(attributeList);
    if (namespace_id == null) return null;
    return resolveNamespaceValue(attributeList);
  }

  public static @Nullable JSPackageStatement findPackageStatement(JSFile file) {
    JSPackageStatement packageStatement = null;

    PsiElement[] statements = JSStubBasedPsiTreeUtil.getChildrenByType(file, JSExtendedLanguagesTokenSetProvider.SOURCE_ELEMENTS);
    for (PsiElement statement : statements) {
      if (statement instanceof JSPackageStatement) {
        packageStatement = (JSPackageStatement)statement;
        break;
      }
    }
    return packageStatement;
  }

  // ActionScript specific
  public static @Nullable JSClass findClass(JSFile file) {
    JSQualifiedNamedElement element = findQualifiedElement(file);
    return element instanceof JSClass ? (JSClass)element : null;
  }

  // ActionScript specific
  public static @Nullable JSQualifiedNamedElement findQualifiedElement(JSFile file) {
    final JSNamedElement mainDeclaredElement = ActionScriptResolveUtil.findMainDeclaredElement((PsiFileImpl)file);
    return mainDeclaredElement instanceof JSQualifiedNamedElement ? (JSQualifiedNamedElement)mainDeclaredElement : null;
  }
}
