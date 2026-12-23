package com.intellij.lang.javascript.uml;

import com.intellij.diagram.AbstractUmlVisibilityManager;
import com.intellij.diagram.VisibilityLevel;
import com.intellij.lang.javascript.flex.FlexBundle;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeListOwner;
import com.intellij.lang.javascript.psi.util.JSUtils;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.psi.PsiElement;
import com.intellij.util.ArrayUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class FlashUmlVisibilityManager extends AbstractUmlVisibilityManager {

  private static final JSAttributeList.AccessType[] ACCESS_TYPES =
    {JSAttributeList.AccessType.PUBLIC, JSAttributeList.AccessType.PROTECTED, JSAttributeList.AccessType.PACKAGE_LOCAL,
      JSAttributeList.AccessType.PRIVATE};

  private static final List<VisibilityLevel> predefinedLevels = new ArrayList<>();

  static {
    for (JSAttributeList.AccessType accessType : ACCESS_TYPES) {
      predefinedLevels
        .add(new VisibilityLevel(accessType.name(), FlexBundle
          .message("javascript.uml.visibility." + StringUtil.toLowerCase(accessType.name()))));
    }
  }

  private static final Comparator<VisibilityLevel> COMPARATOR = (o1, o2) -> {
    final int ind1 = predefinedLevels.indexOf(o1);
    final int ind2 = predefinedLevels.indexOf(o2);
    return ind1 == ind2 ? 0 : ind1 < 0 ? 1 : ind1 - ind2;
  };

  //@Override
  //public boolean isVisible(PsiElement element) {
  //  // TODO: support namespaces
  //  return super.isVisible(element);
  //}

  @Override
  public VisibilityLevel @NotNull [] getVisibilityLevels() {
    return predefinedLevels.toArray(VisibilityLevel.EMPTY_ARRAY);
  }

  @Override
  public VisibilityLevel getVisibilityLevel(@Nullable Object element) {
    // TODO: support namespaces

    if (element instanceof JSAttributeListOwner) {
      JSAttributeList attributeList = ((JSAttributeListOwner)element).getAttributeList();
      JSAttributeList.AccessType accessType =
        attributeList != null ? attributeList.getAccessType() : JSUtils.getImplicitAccessType((PsiElement)element);

      return predefinedLevels.get(ArrayUtil.indexOf(ACCESS_TYPES, accessType));
    }
    return null;
  }

  @Override
  public @NotNull Comparator<VisibilityLevel> getComparator() {
    return COMPARATOR;
  }
}
