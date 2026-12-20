package com.intellij.lang.actionscript.psi;

import com.intellij.lang.javascript.psi.JSEmbeddedContent;
import com.intellij.lang.javascript.psi.JSExecutionScope;
import com.intellij.lang.javascript.psi.JSFile;
import com.intellij.lang.javascript.psi.JSNamedElement;
import com.intellij.lang.javascript.psi.JSObjectLiteralExpression;
import com.intellij.lang.javascript.psi.StubSafe;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeListOwner;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.impl.JSStubElementImpl;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.search.GlobalSearchScope;
import com.intellij.psi.search.LocalSearchScope;
import com.intellij.psi.search.SearchScope;
import com.intellij.psi.util.PsiTreeUtil;
import org.jetbrains.annotations.NotNull;

public final class ActionScriptUseScopeProvider {

  @StubSafe
  public static @NotNull <T extends JSStubElementImpl & JSNamedElement> SearchScope findUseScope(final @NotNull T element) {
    if (!(element instanceof JSAttributeListOwner)) {
      return element.getDefaultUseScope();
    }

    // TODO strictly, getParentOfType is valid, i.e. for catch block stub is not created.
    // We need to keep if symbol is local or global in stubs.
    PsiElement scope = PsiTreeUtil.getContextOfType(element, JSClass.class,
                                                    JSObjectLiteralExpression.class, JSExecutionScope.class);
    PsiElement scopeElement = scope;

    final PsiFile file = element.getContainingFile().getOriginalFile();

    if (scope instanceof JSFile) {
      final PsiElement xmlFromContext = ActionScriptResolveUtil.getClassReferenceForXmlFromContext(scope);

      if (xmlFromContext != scope) {
        scope = xmlFromContext;
        scopeElement = scope.getContainingFile();
      }
      else {
        scope = null;
      }
    }

    if (scope != null) {
      if (scope instanceof JSClass) {
        final JSAttributeList attributeList = ((JSAttributeListOwner)element).getAttributeList();

        if (attributeList == null || attributeList.getAccessType() != JSAttributeList.AccessType.PRIVATE) {
          return element.getDefaultUseScope();
        }
      }

      if (scope instanceof JSEmbeddedContent) {
        return new LocalSearchScope(scopeElement.getContainingFile());
      }

      return new LocalSearchScope(scopeElement);
    }

    if (ActionScriptResolveUtil.isFileLocalSymbol(element)) {
      return GlobalSearchScope.fileScope(file);
    }

    return element.getDefaultUseScope();
  }
}
