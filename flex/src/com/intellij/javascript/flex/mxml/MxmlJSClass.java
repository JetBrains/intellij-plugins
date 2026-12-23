// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.javascript.flex.mxml;

import com.intellij.javascript.flex.FlexPredefinedTagNames;
import com.intellij.lang.actionscript.psi.ActionScriptPsiImplUtil;
import com.intellij.lang.javascript.JSLanguageDialect;
import com.intellij.lang.javascript.flex.FlexSupportLoader;
import com.intellij.lang.javascript.flex.XmlBackedJSClassImpl;
import com.intellij.lang.javascript.psi.JSCommonTypeNames;
import com.intellij.lang.javascript.psi.JSField;
import com.intellij.lang.javascript.psi.JSFile;
import com.intellij.lang.javascript.psi.ecmal4.JSAttribute;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeNameValuePair;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSReferenceList;
import com.intellij.lang.javascript.psi.ecmal4.XmlBackedJSClassFactory;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.ImplicitJSFieldImpl;
import com.intellij.lang.javascript.psi.resolve.JSResolveProcessorEx;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.ResolveState;
import com.intellij.psi.scope.PsiScopeProcessor;
import com.intellij.psi.util.CachedValuesManager;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.psi.xml.XmlAttribute;
import com.intellij.psi.xml.XmlElement;
import com.intellij.psi.xml.XmlFile;
import com.intellij.psi.xml.XmlTag;
import com.intellij.util.ArrayUtil;
import com.intellij.util.IncorrectOperationException;
import com.intellij.util.SmartList;
import org.jetbrains.annotations.NonNls;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;


public class MxmlJSClass extends XmlBackedJSClassImpl {
  public static final String OUTER_DOCUMENT_FIELD_NAME = "outerDocument";
  public static final @NonNls String XML_TAG_NAME = "XML";
  public static final @NonNls String XMLLIST_TAG_NAME = "XMLList";
  public static final @NonNls String PRIVATE_TAG_NAME = MxmlLanguageInjector.PRIVATE_TAG_NAME;
  public static final @NonNls String MXML_URI4 = "library://ns.adobe.com/flex/spark";
  public static final @NonNls String MXML_URI5 = "library://ns.adobe.com/flex/halo";
  public static final @NonNls String MXML_URI6 = "library://ns.adobe.com/flex/mx";
  public static final @NonNls String[] MXML_URIS = {FlexSupportLoader.MXML_URI, FlexSupportLoader.MXML_URI3, MXML_URI4, MXML_URI5, MXML_URI6};
  public static final @NonNls String[] FLEX_4_NAMESPACES = {FlexSupportLoader.MXML_URI3, MXML_URI4, MXML_URI5, MXML_URI6};
  private static final String OPERATION_TAG_NAME = "operation";
  private static final String HTTP_SERVICE_TAG_NAME = "HTTPService";
  private static final String WEB_SERVICE_TAG_NAME = "WebService";
  private static final String[] REQUEST_TAG_POSSIBLE_NAMESPACES =
    {FlexSupportLoader.MXML_URI, MXML_URI4, MXML_URI6};
  private static final String REQUEST_TAG_NAME = "request";
  private static final String[] TAGS_THAT_ALLOW_ANY_XML_CONTENT = {PRIVATE_TAG_NAME, XML_TAG_NAME, XMLLIST_TAG_NAME,
    FlexPredefinedTagNames.MODEL};
  private static final @NonNls String FXG_SUPER_CLASS = "spark.core.SpriteVisualElement";

  private static final Logger LOG = Logger.getInstance(MxmlJSClass.class);

  private @Nullable String getExplicitName() {
    XmlTag parent = getParent();
    if (parent.getParentTag() != null) {
      return parent.getParentTag().getAttributeValue(CLASS_NAME_ATTRIBUTE_NAME, parent.getParentTag().getNamespace());
    }
    else {
      return null;
    }
  }

  private volatile JSReferenceList myImplementsList;
  private final boolean isFxgBackedClass;

  public MxmlJSClass(XmlTag tag) {
    super(tag);
    final PsiFile psiFile = tag.getContainingFile();
    isFxgBackedClass = psiFile != null && isFxgFile(psiFile);
  }

  public static XmlTag[] findLanguageSubTags(final XmlTag tag, final String languageTagName) {
    return tag.findSubTags(languageTagName, getLanguageNamespace(tag));
  }

  public static boolean isFxgFile(final PsiFile file) {
    return FlexSupportLoader.isFxgFile(file.getViewProvider().getVirtualFile());
  }

  @Override
  public @Nullable JSReferenceList getImplementsList() {
    if (isFxgBackedClass) {
      return null;
    }
    JSReferenceList refList = myImplementsList;

    if (refList == null) {
      final XmlTag rootTag = getParent();
      myImplementsList = refList = createReferenceList(rootTag != null ? rootTag.getAttributeValue(IMPLEMENTS_ATTRIBUTE) : null);
    }
    return refList;
  }

  @Override
  protected String getSuperClassName() {
    if (isFxgBackedClass) {
      return FXG_SUPER_CLASS;
    }
    return super.getSuperClassName();
  }

  @Override
  public String getName() {
    XmlTag parent = getParent();
    if (parent.getParentTag() != null && isComponentTag(parent.getParentTag())) {
      String explicitName = getExplicitName();
      if (explicitName != null) {
        return explicitName;
      }
    }
    return super.getName();
  }

  private static @NotNull List<JSField> computeSkinComponentPredefinedFields(XmlFile file) {
    List<JSField> vars = new SmartList<>();
    for (XmlTag t : file.getDocument().getRootTag().findSubTags(FlexPredefinedTagNames.METADATA, FlexSupportLoader.MXML_URI3)) {
      JSResolveUtil.processInjectedFileForTag(t, new ActionScriptResolveUtil.JSInjectedFilesVisitor() {
        @Override
        protected void process(JSFile file) {
          for (PsiElement elt : file.getChildren()) {
            if (elt instanceof JSAttributeList) {
              JSAttribute[] hostAnnotation = ActionScriptPsiImplUtil.getAttributesByName((JSAttributeList)elt, "HostComponent");

              if (hostAnnotation.length == 1 && vars.isEmpty()) {
                JSAttributeNameValuePair valuePair = hostAnnotation[0].getValueByName(null);

                vars.add(
                  new ImplicitJSFieldImpl(
                    "hostComponent",
                    valuePair != null ? valuePair.getSimpleValue() : JSCommonTypeNames.OBJECT_CLASS_NAME,
                    JSAttributeList.AccessType.PUBLIC,
                    file
                  )
                );
                return;
              }
            }
          }
        }
      });
    }
    return vars;
  }

  private static @NotNull String getLanguageNamespace(final XmlTag rootTag) {
    assert FlexSupportLoader.isFlexMxmFile(rootTag.getContainingFile()) : rootTag.getContainingFile();
    return rootTag.getPrefixByNamespace(FlexSupportLoader.MXML_URI3) != null
           ? FlexSupportLoader.MXML_URI3
           : FlexSupportLoader.MXML_URI;
  }

  @Override
  public void addToImplementsList(String refText) {
    XmlAttribute attribute = getParent().getAttribute(IMPLEMENTS_ATTRIBUTE);
    if (attribute == null) {
      getParent().setAttribute(IMPLEMENTS_ATTRIBUTE, refText);
    }
    else {
      attribute.setValue(attribute.getValue() + ", " + refText);
    }
    myImplementsList = null;
  }

  @Override
  public void removeFromImplementsList(String refText) {
    String[] refs = getImplementsList().getReferenceTexts();
    LOG.assertTrue(ArrayUtil.contains(refText, refs));
    XmlAttribute attribute = getParent().getAttribute(IMPLEMENTS_ATTRIBUTE);
    if (refs.length == 1) {
      attribute.delete();
    }
    else {
      String[] newRefs = ArrayUtil.remove(refs, refText);
      attribute.setValue(StringUtil.join(newRefs, ", "));
    }
    myImplementsList = null;
  }

  public void setBaseComponent(String qName, String prefix, String namespace) {
    setBaseComponent(getParent(), qName, prefix, namespace);
    myExtendsList = null;
  }

  private static void setBaseComponent(XmlTag rootTag, String qName, String prefix, String namespace) {
    Map<String, String> existingPrefix2Namespace = rootTag.getLocalNamespaceDeclarations();
    for (Map.Entry<String, String> entry : existingPrefix2Namespace.entrySet()) {
      if (entry.getValue().equals(namespace)) {
        rootTag.setName(entry.getKey() + ":" + StringUtil.getShortName(qName));
        return;
      }
    }

    int postfix = 1;
    String uniquePrefix = prefix;
    while (existingPrefix2Namespace.containsKey(uniquePrefix)) {
      uniquePrefix = prefix + postfix++;
    }
    rootTag.setName(uniquePrefix + ":" + StringUtil.getShortName(qName));
    rootTag.setAttribute("xmlns:" + uniquePrefix, namespace);
  }

  @Override
  protected void processImplicitMembers(PsiScopeProcessor processor) {
    XmlFile file = (XmlFile)getContainingFile();
    List<JSField> fields = CachedValuesManager.getProjectPsiDependentCache(file, MxmlJSClass::computeSkinComponentPredefinedFields);
    for (JSField var: fields) {
      if (!processor.execute(var, ResolveState.initial())) return;
    }
  }

  @Override
  public boolean processOuterDeclarations(PsiScopeProcessor processor) {
    XmlFile file = (XmlFile)getContainingFile();
    ImplicitJSFieldImpl field = CachedValuesManager.getProjectPsiDependentCache(file, _ -> {
      JSClass cls = XmlBackedJSClassFactory.getXmlBackedClass(file);
      return new ImplicitJSFieldImpl(OUTER_DOCUMENT_FIELD_NAME, cls.getQualifiedName(), JSAttributeList.AccessType.PRIVATE, file);
    });
    return processor.execute(field, ResolveState.initial());
  }

  public static boolean isFxLibraryTag(final XmlTag tag) {
    return tag != null && FlexPredefinedTagNames.LIBRARY.equals(tag.getLocalName()) && FlexSupportLoader.MXML_URI3.equals(tag.getNamespace());
  }

  @Override
  protected boolean canResolveTo(XmlElement element) {
    final XmlTag tag = PsiTreeUtil.getParentOfType(element, XmlTag.class, false);
    if (tag == null) {
      return true;
    }
    // Component tag itself can be referenced by id
    if (!isComponentTag(tag) && getContainingComponent(element) != this) {
      return false;
    }
    return canBeReferencedById(tag);
  }

  @Override
  protected boolean resolveViaImplicitImports(JSResolveProcessorEx processor) {
    return MxmlImplicitImports.resolveTypeNameUsingImplicitImports(processor, this);
  }

  static boolean canBeReferencedById(XmlTag tag) {
    return !isInsideTagThatAllowsAnyXmlContent(tag) && !isOperationTag(tag);
  }

  public static boolean isTagOrInsideTagThatAllowsAnyXmlContent(final XmlTag tag) {
    return isTagThatAllowsAnyXmlContent(tag) || isInsideTagThatAllowsAnyXmlContent(tag);
  }

  public static boolean isInsideTagThatAllowsAnyXmlContent(final XmlTag tag) {
    return isInsideTag(tag, MxmlJSClass::isTagThatAllowsAnyXmlContent);
  }

  public static boolean isTagThatAllowsAnyXmlContent(final XmlTag tag) {
    return tag != null &&
           (FlexSupportLoader.isLanguageNamespace(tag.getNamespace()) &&
            ArrayUtil.contains(tag.getLocalName(), TAGS_THAT_ALLOW_ANY_XML_CONTENT) || isWebOrHttpServiceRequestTag(tag));
  }

  private static boolean isOperationTag(final XmlTag tag) {
    return OPERATION_TAG_NAME.equals(tag.getLocalName()) && ArrayUtil.contains(tag.getNamespace(), REQUEST_TAG_POSSIBLE_NAMESPACES);
  }

  private static boolean isWebOrHttpServiceRequestTag(final XmlTag tag) {
    if (ArrayUtil.contains(tag.getNamespace(), REQUEST_TAG_POSSIBLE_NAMESPACES) && REQUEST_TAG_NAME.equals(tag.getLocalName())) {
      final XmlTag parentTag = tag.getParentTag();
      if (parentTag != null && ArrayUtil.contains(parentTag.getNamespace(), REQUEST_TAG_POSSIBLE_NAMESPACES)) {
        if (HTTP_SERVICE_TAG_NAME.equals(parentTag.getLocalName())) {
          return true;
        }
        else if (OPERATION_TAG_NAME.equals(parentTag.getLocalName())) {
          final XmlTag parentParentTag = parentTag.getParentTag();
          if (parentParentTag != null &&
              ArrayUtil.contains(parentParentTag.getNamespace(), REQUEST_TAG_POSSIBLE_NAMESPACES) &&
              WEB_SERVICE_TAG_NAME.equals(parentParentTag.getLocalName())) {
            return true;
          }
        }
      }
    }
    return false;
  }


  @Override
  public JSFile createScriptTag() throws IncorrectOperationException {
    final XmlTag rootTag = getParent();

    if (rootTag != null) {
      String ns = getLanguageNamespace(rootTag);

      final String emptyText = "\n";
      for (XmlTag tag : rootTag.getSubTags()) {
        if (FlexPredefinedTagNames.SCRIPT.equals(tag.getLocalName()) && ns.equals(tag.getNamespace())) {
          tag.getValue().setText(emptyText);
          return findFirstScriptTag();
        }
      }

      rootTag.add(rootTag.createChildTag(FlexPredefinedTagNames.SCRIPT, ns, CDATA_START + emptyText + CDATA_END, false));
      return findFirstScriptTag();
    }
    return null;
  }

  @Override
  protected JSLanguageDialect getClassLanguage() {
    return FlexSupportLoader.ECMA_SCRIPT_L4;
  }
}
