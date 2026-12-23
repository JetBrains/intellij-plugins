package com.intellij.javascript.flex;

import com.intellij.codeInsight.hint.api.impls.XmlParameterInfoHandler;
import com.intellij.lang.javascript.JSTokenTypes;
import com.intellij.lang.javascript.psi.ecmal4.JSAttribute;
import com.intellij.lang.javascript.psi.ecmal4.impl.JSAttributeImpl;
import com.intellij.lang.parameterInfo.CreateParameterInfoContext;
import com.intellij.lang.parameterInfo.ParameterInfoHandler;
import com.intellij.lang.parameterInfo.ParameterInfoUIContext;
import com.intellij.lang.parameterInfo.ParameterInfoUtils;
import com.intellij.lang.parameterInfo.UpdateParameterInfoContext;
import com.intellij.xml.XmlElementDescriptor;
import org.jetbrains.annotations.NotNull;

/**
 * @author Maxim.Mossienko
 */
public class JSAnnotationParameterInfoHandler implements ParameterInfoHandler<JSAttribute, XmlElementDescriptor> {

  @Override
  public JSAttribute findElementForParameterInfo(final @NotNull CreateParameterInfoContext context) {
    JSAttribute attribute = ParameterInfoUtils.findParentOfType(context.getFile(), context.getOffset(), JSAttribute.class);

    if (attribute != null) {
      XmlElementDescriptor elementDescriptor = ((JSAttributeImpl)attribute).getBackedDescriptor();
      if (elementDescriptor != null) {
        context.setItemsToShow(new Object[] {elementDescriptor});
        return attribute;
      }
    }
    return null;
  }

  @Override
  public void showParameterInfo(final @NotNull JSAttribute element, final @NotNull CreateParameterInfoContext context) {
    context.showHint(element,element.getTextOffset(), this);
  }

  @Override
  public JSAttribute findElementForUpdatingParameterInfo(final @NotNull UpdateParameterInfoContext context) {
    return ParameterInfoUtils.findParentOfType(context.getFile(), context.getOffset(), JSAttribute.class);
  }

  @Override
  public void updateParameterInfo(final @NotNull JSAttribute parameterOwner, final @NotNull UpdateParameterInfoContext context) {
    final int currentParameterIndex = ParameterInfoUtils.getCurrentParameterIndex(parameterOwner.getNode(), context.getOffset(), JSTokenTypes.COMMA);
    context.setCurrentParameter(currentParameterIndex);
  }

  @Override
  public void updateUI(final XmlElementDescriptor p, final @NotNull ParameterInfoUIContext context) {
    JSAttribute attr = (JSAttribute)context.getParameterOwner();
    XmlParameterInfoHandler.updateElementDescriptor(p, context, s -> attr.getValueByName(s) != null);
  }

}