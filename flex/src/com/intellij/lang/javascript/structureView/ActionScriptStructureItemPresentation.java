package com.intellij.lang.javascript.structureView;

import com.intellij.ide.IconProvider;
import com.intellij.lang.actionscript.psi.ActionScriptPsiImplUtil;
import com.intellij.lang.javascript.flex.FlexSupportLoader;
import com.intellij.lang.javascript.psi.ecmal4.JSAttribute;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeNameValuePair;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.xml.XmlTag;
import com.intellij.xml.XmlElementDescriptor;
import org.jetbrains.annotations.Nullable;

import javax.swing.Icon;
import javax.swing.ImageIcon;
import java.util.HashMap;
import java.util.Map;

public final class ActionScriptStructureItemPresentation {
  private static final Map<String, Icon> myQNameToIconMap = new HashMap<>();
  private static long myQNameToIconModificationCount;

  private ActionScriptStructureItemPresentation() {
  }

  public static @Nullable Icon getIcon(XmlTag tag) {
    if (tag == null || !FlexSupportLoader.isFlexMxmFile(tag.getContainingFile())) {
      return null;
    }

    Icon icon;
    final long count = tag.getManager().getModificationTracker().getModificationCount();
    final String tagName = tag.getName();

    if (myQNameToIconModificationCount == count) {
      icon = myQNameToIconMap.get(tagName);
      if (icon != null) return icon;
      if (myQNameToIconMap.containsKey(tagName)) return null;
    }
    else {
      myQNameToIconMap.clear();
      myQNameToIconModificationCount = count;
    }

    myQNameToIconMap.put(tagName, icon = findIcon(tag));
    return icon;
  }

  private static Icon findIcon(XmlTag tag) {
    final JSClass aClass = ActionScriptResolveUtil.getClassFromTagNameInMxml(tag.getFirstChild());
    if (aClass != null) {
      final JSAttributeList attributeList = aClass.getAttributeList();

      if (attributeList != null) {
        final JSAttribute[] attrs = ActionScriptPsiImplUtil.getAttributesByName(attributeList, "IconFile");

        if (attrs.length > 0) {
          final JSAttributeNameValuePair pair = attrs[0].getValueByName(null);

          if (pair != null) {
            final String s = pair.getSimpleValue();
            final VirtualFile file = aClass.getContainingFile().getVirtualFile();

            if (file != null) {
              final VirtualFile parent = file.getParent();
              final VirtualFile child = parent != null && s != null ? parent.findChild(s) : null;
              if (child != null) {
                return new ImageIcon(child.getPath());
              }
            }
          }
        }
      }
    }

    final XmlElementDescriptor descriptor = tag.getDescriptor();
    if (descriptor instanceof IconProvider && aClass != null) {
      return ((IconProvider)descriptor).getIcon(aClass, 0);
    }

    return null;
  }
}
