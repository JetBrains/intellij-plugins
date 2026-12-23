package com.intellij.javascript.flex.documentation;

import com.intellij.lang.javascript.documentation.JSDocumentationBuilder;
import com.intellij.lang.javascript.documentation.JSDocumentationProvider;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeNameValuePair;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.psi.PsiElement;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * @author Konstantin.Ulitin
 */
public class FlexDocumentationBuilder extends JSDocumentationBuilder {
  FlexDocumentationBuilder(PsiElement element,
                           PsiElement _contextElement,
                           JSDocumentationProvider provider) {
    super(element, _contextElement, provider);
  }

  @Override
  public void fillEvaluatedType() {
  }

  @Override
  public boolean showDoc() {
    return false;
  }

  @Override
  protected @Nullable String getNameWithoutDeclaration(@NotNull PsiElement element) {
    return element instanceof JSAttributeNameValuePair pair ? StringUtil.notNullize(pair.getSimpleValue()) : null;
  }
}
