package com.intellij.javascript.flex;

import com.intellij.lang.javascript.psi.JSCommonTypeNames;
import com.intellij.lang.javascript.psi.JSType;
import com.intellij.lang.javascript.psi.ecmal4.impl.ActionScriptDocReferenceSet;
import com.intellij.lang.javascript.psi.jsdoc.JSDocBlockTags;
import com.intellij.lang.javascript.psi.jsdoc.JSDocInlineTag;
import com.intellij.lang.javascript.psi.jsdoc.JSDocTag;
import com.intellij.lang.javascript.psi.jsdoc.JSDocTagDefinition;
import com.intellij.lang.javascript.psi.jsdoc.JSDocTagNamepath;
import com.intellij.lang.javascript.psi.jsdoc.JSDocTagType;
import com.intellij.lang.javascript.psi.jsdoc.impl.JSDocParamReference;
import com.intellij.lang.javascript.psi.jsdoc.impl.JSDocReferenceSet;
import com.intellij.lang.javascript.psi.types.JSTypeParser;
import com.intellij.lang.javascript.psi.types.JSTypeVisitor;
import com.intellij.openapi.util.Pair;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiReference;
import com.intellij.psi.PsiReferenceProvider;
import com.intellij.util.ProcessingContext;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Gives the ASDoc references of a namepath or a type of a documentation tag in an ActionScript file.
 */
final class ActionScriptDocReferenceProvider extends PsiReferenceProvider {
  private static final Set<JSDocBlockTags> SOFT_TAGS = Set.of(JSDocBlockTags.THROWS, JSDocBlockTags.MODULE,
                                                              JSDocBlockTags.EVENT, JSDocBlockTags.SEE,
                                                              JSDocBlockTags.RETURNS);

  private static final Pattern REPLACE_ASTERISKS_PATTERN = Pattern.compile("\\n\\s*\\*?");

  @Override
  public PsiReference @NotNull [] getReferencesByElement(@NotNull PsiElement element, @NotNull ProcessingContext context) {
    PsiElement parent = element.getParent();
    if (element instanceof JSDocTagNamepath namepath) {
      JSDocTagDefinition definition = parent instanceof JSDocTag tag ? tag.getTagDefinition()
                                      : parent instanceof JSDocInlineTag inlineTag ? inlineTag.getTagDefinition()
                                      : null;
      if (definition == null) return PsiReference.EMPTY_ARRAY;
      String text = element.getText();
      boolean isEnclosed = indexOfOptionalDelimiter(text) == 0 || isWithinBackticksOrBraces(text);
      int equals = text.indexOf('=');
      if (equals < 0) equals = text.length();
      text = isEnclosed ? text.substring(1, Math.min(equals, text.length() - 1)) : text.substring(0, equals);
      return createReferences(namepath, StringUtil.trimTrailing(text, '.'), isEnclosed ? 1 : 0, definition, true,
                              isSeeTagWithHardNamepathReference(text, definition));
    }
    if (element instanceof JSDocTagType && parent instanceof JSDocTag tag) {
      String text = element.getText();
      boolean isEnclosed = text.startsWith("{") && text.endsWith("}");
      return createReferences(element, isEnclosed ? text.substring(1, text.length() - 1) : text, isEnclosed ? 1 : 0,
                              tag.getTagDefinition(), false, isEnclosed);
    }
    return PsiReference.EMPTY_ARRAY;
  }

  private static PsiReference @NotNull [] createReferences(@NotNull PsiElement element,
                                                           @NotNull String text,
                                                           int offset,
                                                           @NotNull JSDocTagDefinition definition,
                                                           boolean isNamepath,
                                                           boolean forceHard) {
    boolean soft = !forceHard
                   && (SOFT_TAGS.contains(definition) || (JSDocBlockTags.CLASS.equals(definition) && !text.contains(".")));

    // keep the offsets of the references
    Matcher matcher = REPLACE_ASTERISKS_PATTERN.matcher(text);
    StringBuilder builder = new StringBuilder(text);
    while (matcher.find()) {
      builder.replace(matcher.start(), matcher.end(), StringUtil.repeatSymbol(' ', matcher.end() - matcher.start()));
    }
    text = StringUtil.trimEnd(builder.toString(), "()");

    if (isNamepath
        && JSDocBlockTags.PARAM.equals(definition)
        && element.getParent() instanceof JSDocTag tag
        && !StringUtil.equalsIgnoreCase(tag.getName(), "config")) {
      return JSDocParamReference.createReferences((JSDocTagNamepath)element, List.of(Pair.create(offset, text)));
    }

    List<String> names = new ArrayList<>();
    JSTypeParser typeParser = new JSTypeParser(element.getProject(), text, new JSTypeVisitor() {
      @Override
      public void visitSingleType(int startOffset, @Nullable JSType type, @NotNull String name) {
        if (!JSCommonTypeNames.NON_REFERENCE_TYPES.contains(name)) {
          names.add(name);
        }
      }
    });
    boolean parsedSuccessfully = (isNamepath ? typeParser.parseNamepath() : typeParser.parseParameterType()) != null;

    List<PsiReference> result = new ArrayList<>();
    if (parsedSuccessfully) {
      for (String name : names) {
        Collections.addAll(result, new ActionScriptDocReferenceSet(element, name, 0, soft).getReferences());
      }
    }
    else {
      Collections.addAll(result, new JSDocReferenceSet(element, text, offset, soft).getReferences());
    }
    return result.toArray(PsiReference.EMPTY_ARRAY);
  }

  private static boolean isSeeTagWithHardNamepathReference(String text, JSDocTagDefinition definition) {
    if (definition != JSDocBlockTags.SEE) return false;
    if (text.indexOf('#') != -1) { //Array#length, flash.ui.ContextMenu#customItems, #updateProperties()
      return true;
    }
    int dotPos = text.lastIndexOf('.');
    return dotPos != -1 && dotPos + 1 < text.length() && Character.isUpperCase(text.charAt(dotPos + 1)); // flash.ui.ContextMenu
  }

  private static boolean isWithinBackticksOrBraces(@NotNull String text) {
    return (text.startsWith("`") && text.endsWith("`"))
           || (text.startsWith("{") && text.endsWith("}"));
  }

  private static int indexOfOptionalDelimiter(@NotNull String text) {
    int index = text.indexOf('[');
    if (index >= 0) return text.endsWith("]") ? index : -1;
    index = text.indexOf('(');
    if (index == 0) return text.endsWith(")") ? index : -1;
    return -1;
  }
}
