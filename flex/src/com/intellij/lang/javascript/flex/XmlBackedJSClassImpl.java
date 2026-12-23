package com.intellij.lang.javascript.flex;

import com.intellij.javascript.flex.mxml.MxmlLanguageInjector;
import com.intellij.lang.ASTNode;
import com.intellij.lang.Language;
import com.intellij.lang.actionscript.psi.ActionScriptPsiImplUtil;
import com.intellij.lang.injection.InjectedLanguageManager;
import com.intellij.lang.injection.MultiHostRegistrar;
import com.intellij.lang.javascript.JSLanguageDialect;
import com.intellij.lang.javascript.dialects.JSDialectSpecificHandlersFactory;
import com.intellij.lang.javascript.index.JSElementProxy;
import com.intellij.lang.javascript.index.JSIndexContentSupport;
import com.intellij.lang.javascript.psi.JSCallExpression;
import com.intellij.lang.javascript.psi.JSFile;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSQualifiedName;
import com.intellij.lang.javascript.psi.JSQualifiedNameImpl;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.JSVarStatement;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSReferenceList;
import com.intellij.lang.javascript.psi.ecmal4.XmlBackedJSClass;
import com.intellij.lang.javascript.psi.ecmal4.XmlBackedJSClassFactory;
import com.intellij.lang.javascript.psi.ecmal4.XmlBackedJSClassProvider;
import com.intellij.lang.javascript.psi.ecmal4.impl.ActionScriptClassBase;
import com.intellij.lang.javascript.psi.impl.JSChangeUtil;
import com.intellij.lang.javascript.psi.impl.JSOffsetBasedImplicitElement;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.JSImportHandler;
import com.intellij.lang.javascript.psi.resolve.JSResolveProcessorEx;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.lang.javascript.psi.stubs.JSClassStub;
import com.intellij.lang.javascript.psi.stubs.JSImplicitElement;
import com.intellij.openapi.util.Condition;
import com.intellij.openapi.util.Key;
import com.intellij.openapi.util.Ref;
import com.intellij.openapi.util.TextRange;
import com.intellij.openapi.util.io.FileUtilRt;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.psi.LiteralTextEscaper;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiLanguageInjectionHost;
import com.intellij.psi.PsiWhiteSpace;
import com.intellij.psi.ResolveState;
import com.intellij.psi.SmartPointerManager;
import com.intellij.psi.XmlRecursiveElementVisitor;
import com.intellij.psi.codeStyle.CodeStyleManager;
import com.intellij.psi.impl.source.resolve.FileContextUtil;
import com.intellij.psi.impl.source.resolve.reference.impl.providers.FileReferenceUtil;
import com.intellij.psi.scope.PsiScopeProcessor;
import com.intellij.psi.search.PsiElementProcessor;
import com.intellij.psi.util.CachedValuesManager;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.psi.xml.XmlAttribute;
import com.intellij.psi.xml.XmlAttributeValue;
import com.intellij.psi.xml.XmlDocument;
import com.intellij.psi.xml.XmlElement;
import com.intellij.psi.xml.XmlFile;
import com.intellij.psi.xml.XmlTag;
import com.intellij.psi.xml.XmlTagChild;
import com.intellij.psi.xml.XmlText;
import com.intellij.util.IncorrectOperationException;
import com.intellij.util.Processor;
import com.intellij.util.containers.ContainerUtil;
import com.intellij.xml.XmlElementDescriptor;
import icons.FlexIcons;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NonNls;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.Icon;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * @author Maxim.Mossienko
 */
public class XmlBackedJSClassImpl extends ActionScriptClassBase<JSClassStub<?>> implements XmlBackedJSClass {
  public static final @NonNls String COMPONENT_TAG_NAME = "Component";
  public static final @NonNls String CLASS_NAME_ATTRIBUTE_NAME = "className";
  public static final @NonNls String SCRIPT_TAG_NAME = "Script";

  protected static final String CDATA_START = "<![CDATA[";
  protected static final String CDATA_END = "]]>";
  protected static final String IMPLEMENTS_ATTRIBUTE = "implements";
  public static final String SOURCE_ATTR = "source";

  protected volatile JSReferenceList myExtendsList;
  private volatile JSAttributeList myAttributeList;

  public XmlBackedJSClassImpl(XmlTag tag) {
    super(tag.getNode());
  }

  @Override
  public @Nullable JSReferenceList getExtendsList() {
    JSReferenceList refList = myExtendsList;
    if (refList == null) {
      refList = createReferenceList(getSuperClassName());
      if (refList != null) {
        refList.getParent().putUserData(JSResolveUtil.contextKey, this);
        myExtendsList = refList;
      }
    }
    return refList;
  }

  protected String getSuperClassName() {
    return getParent().getLocalName();
  }

  protected @Nullable JSReferenceList createReferenceList(String s) {
    if (s == null) return null;
    String text = "class C extends " + s + " {}";
    final JSClass element = createDummyClass(text);
    return element != null ? element.getExtendsList() : null;
  }

  private JSClass createDummyClass(String text) {
    PsiElement psi =
      JSChangeUtil.createJSTreeFromText(getProject(), text, getClassLanguage()).getPsi();
    if (!(psi instanceof JSClass element)) return null;
    element.putUserData(JSResolveUtil.contextKey, this);
    element.getContainingFile().putUserData(JSResolveUtil.contextKey, this);
    return element;
  }

  protected JSLanguageDialect getClassLanguage() {
    return FlexSupportLoader.ECMA_SCRIPT_L4;
  }

  @Override
  public @NotNull Language getLanguage() {
    return getClassLanguage();
  }

  @Override
  protected Icon getBaseIcon() {
    return FlexIcons.Classes.XmlBackedClass;
  }

  @Override
  public int getTextOffset() {
    return 0;
  }

  @Override
  public @Nullable JSReferenceList getImplementsList() {
    return null;
  }

  public static boolean isImplementsAttribute(JSFile file) {
    PsiElement context = file.getContext();
    if (context instanceof XmlAttributeValue && IMPLEMENTS_ATTRIBUTE.equals(((XmlAttribute)context.getParent()).getName())) {
      return true;
    }
    return file.getUserData(JSResolveUtil.contextKey) instanceof XmlBackedJSClassImpl;
  }

  public void addToImplementsList(String refText) {
    throw new UnsupportedOperationException();
  }

  public void removeFromImplementsList(String refText) {
    throw new UnsupportedOperationException();
  }

  @Override
  public @NotNull PsiElement getNavigationElement() {
    return getParent();
  }

  @Override
  public String getName() {
    final PsiFile psi = getParent().getContainingFile().getOriginalFile();
    return FileUtilRt.getNameWithoutExtension(psi.getName());
  }

  @Override
  public @Nullable JSQualifiedName getNamespace() {
    final PsiFile containingFile = getNode().getPsi().getContainingFile();
    final String expectedPackageNameFromFile =
      JSResolveUtil.getExpectedPackageNameFromFile(containingFile.getOriginalFile().getVirtualFile(), containingFile.getProject());
    if (expectedPackageNameFromFile != null && !expectedPackageNameFromFile.isEmpty()) {
      return JSQualifiedNameImpl.fromQualifiedName(expectedPackageNameFromFile);
    }

    return null;
  }

  @Override
  public boolean isInterface() {
    return false;
  }

  @Override
  public boolean isDeprecated() {
    return ActionScriptPsiImplUtil.isDeprecatedFromAttribute(this);
  }

  @Override
  public @Nullable ASTNode findNameIdentifier() {
    return getParent().getNode();
  }

  @Override
  public PsiElement setName(@NonNls @NotNull String name) throws IncorrectOperationException {
    final int i = name.lastIndexOf('.');
    if (i != -1) name = name.substring(0, i);
    ActionScriptPsiImplUtil.updateFileName(this, name, getName());
    return null;
  }

  @Override
  public @Nullable JSAttributeList getAttributeList() {
    JSAttributeList attrList = myAttributeList;
    if (attrList == null) { // TODO: MetaData tags can be moved here
      final JSClass element = createDummyClass("public class C {}");
      attrList = element != null ? element.getAttributeList() : null;
      myAttributeList = attrList;
    }
    return attrList;
  }

  public boolean processInjectedFiles(Processor<? super JSFile> processor) {
    List<JSFile> scripts = CachedValuesManager.getProjectPsiDependentCache(getParent(), XmlBackedJSClassImpl::calcInjectedScripts);
    return ContainerUtil.process(scripts, processor);
  }

  @Override
  protected boolean processMembers(final PsiScopeProcessor processor,
                                   final ResolveState substitutor,
                                   final PsiElement lastParent,
                                   final PsiElement place) {
    boolean b = processInjectedFiles(jsFile -> {
      ResolveState state = ResolveState.initial().put(PROCESS_XML_BACKED_CLASS_MEMBERS_HINT, Boolean.TRUE);
      return jsFile.processDeclarations(processor, state, null, place);
    });

    if (!b) return false;
    if (place instanceof JSReferenceExpression && place.getParent() instanceof JSCallExpression) return true;

    processImplicitMembers(processor);

    final PsiFile xmlFile = getParent().getContainingFile();

    final Map<String, Collection<JSElementProxy>> implicitElements =
      JSIndexContentSupport.getInstance().getImplicitElements(xmlFile);
    for (JSElementProxy jsElementProxy : ContainerUtil.concat(implicitElements.values())) {
      final JSOffsetBasedImplicitElement implicitElement = jsElementProxy.toOffsetBasedImplicitElement(xmlFile);

      if (implicitElement.getType() == JSImplicitElement.Type.Tag) {
        final PsiElement elementAtOffset = implicitElement.getElementAtOffset();
        final XmlAttributeValue xmlAttributeValue = PsiTreeUtil.getParentOfType(elementAtOffset, XmlAttributeValue.class, false);
        if (xmlAttributeValue == null) continue;

        // inline components (XmlBackedClass for non root tag) should not be resolved into fields of root class and vice versa
        if (!canResolveTo(xmlAttributeValue)) continue;

        if (!processor.execute(implicitElement, ResolveState.initial())) {
          return false;
        }
      }
    }

    return true;
  }

  protected void processImplicitMembers(PsiScopeProcessor processor) {
  }

  @Override
  public boolean processOuterDeclarations(PsiScopeProcessor processor) {
    return true;
  }

  @Override
  public void visitInjectedFiles(InjectedFileVisitor visitor) {
    new InjectedScriptsVisitor(XmlBackedJSClassFactory.getRootTag((XmlFile)getContainingFile()), null, true, true, visitor, true).go();
  }

  protected boolean canResolveTo(XmlElement element) {
    return true;
  }

  @Override
  public boolean processDeclarations(final @NotNull PsiScopeProcessor processor,
                                     final @NotNull ResolveState substitutor,
                                     final PsiElement lastParent,
                                     final @NotNull PsiElement place) {
    boolean b = super.processDeclarations(processor, substitutor, lastParent, place);
    processor.handleEvent(PsiScopeProcessor.Event.SET_DECLARATION_HOLDER, getParent());

    if (b &&
        lastParent == this && // resolve imports only from our parent, in particular resolving package reference should get proper scope
        ActionScriptResolveUtil.shouldProcessImports(place, processor)
    ) {
      b = ActionScriptResolveUtil.tryResolveImports(processor, this, place);
      if (!b) return false;
      b = doImportFromScripts(processor, place);
    }

    return b;
  }

  public boolean doImportFromScripts(final PsiScopeProcessor processor, final PsiElement place) {
    PsiElement context = place.getContainingFile().getContext();
    if (context instanceof XmlText) {
      context = context.getParent();
    }

    boolean notResolvingTypeViaImport = !(place instanceof JSFile);

    if (context instanceof XmlAttributeValue && ActionScriptResolveUtil.getElementThatShouldBeQualified(place, null) == null ||
        context instanceof XmlTag && (!SCRIPT_TAG_NAME.equals(((XmlTag)context).getLocalName()) || notResolvingTypeViaImport) ||
        context == null) {
      final boolean useImports = ActionScriptResolveUtil.shouldProcessImports(place, processor);
      final Ref<Boolean> adequatePlace = new Ref<>(false);

      if (processor instanceof JSResolveProcessorEx processorEx && processorEx.getName() != null) {
        if (!resolveViaImplicitImports(processorEx)) return false;
      }

      boolean b = processInjectedFiles(file -> {
        if (ActionScriptResolveUtil.isAdequatePlaceForImport(file, place, processor)) {
          final JSImportHandler importHandler = JSDialectSpecificHandlersFactory.forElement(file).getImportHandler();
          if (useImports && !importHandler.importClass(processor, file)) return false;
          adequatePlace.set(true);
        }
        return true;
      });
      if (!b) return false;

      if (adequatePlace.get() && processor instanceof JSResolveProcessorEx processorEx) {
        if (!processComponentNames(processorEx)) return false;
      }
    }

    if (processor instanceof JSResolveProcessorEx processorEx &&
        ActionScriptResolveUtil.shouldProcessTopLevelGlobalContext(place, processor) &&
        notResolvingTypeViaImport) {
      if (!ActionScriptResolveUtil.processGlobalThings(processorEx, ResolveState.initial(), place, this)) return false;
    }
    return true;
  }

  protected boolean resolveViaImplicitImports(JSResolveProcessorEx processor) {
    return true;
  }

  private boolean processComponentNames(JSResolveProcessorEx processor) {
    String s = processor.getName();
    Map<String, String> value =
      CachedValuesManager.getProjectPsiDependentCache(getParent(), XmlBackedJSClassImpl::calcComponentImports);

    if (s != null) {
      String qName = value.get(s);
      if (qName != null) {
        PsiElement clazz =
          JSDialectSpecificHandlersFactory.forLanguage(getClassLanguage()).getClassResolver().findClassByQName(qName, this);
        if (clazz != null) return processor.execute(clazz, ResolveState.initial());
      }
      else {
        String qualifiedNameToImport = ActionScriptResolveUtil.getQualifiedNameToImport(processor);
        if (qualifiedNameToImport != null) {
          PsiElement clazz = JSDialectSpecificHandlersFactory.forLanguage(getClassLanguage()).getClassResolver().findClassByQName(
            qualifiedNameToImport, this);
          if (clazz != null) {
            for (String componentQName : value.values()) {
              if (!StringUtil.getPackageName(componentQName).equals(StringUtil.getPackageName(qualifiedNameToImport))) continue;
              if (!processor.execute(clazz, ResolveState.initial())) return false;
            }
          }
        }
      }
    }
    else {
      for (String qName : value.values()) {
        PsiElement clazz = JSDialectSpecificHandlersFactory.forElement(this).getClassResolver().findClassByQName(qName, this);
        if (clazz != null && !processor.execute(clazz, ResolveState.initial())) return false;
      }
    }
    return true;
  }

  private static @NotNull List<JSFile> calcInjectedScripts(XmlTag tag) {
    final List<JSFile> injectedFiles = new ArrayList<>(2);
    PsiFile xmlFile = tag.getContainingFile();
    if (xmlFile instanceof XmlFile) {
      new InjectedScriptsVisitor(tag, XmlBackedJSClassProvider.forFile((XmlFile)xmlFile), false, false,
                                 (rootTag, file) -> injectedFiles.add(file), true).go();
    }
    return injectedFiles;
  }

  private static @NotNull Map<String, String> calcComponentImports(XmlTag t) {
    Map<String, String> cachedComponentImports = new HashMap<>();
    t.accept(new XmlRecursiveElementVisitor() {
      @Override
      public void visitXmlTag(@NotNull XmlTag tag) {
        if (tag != t && isComponentTag(tag)) {
          // don't go into child components
          return;
        }

        XmlElementDescriptor descriptor = tag.getDescriptor();
        if (descriptor != null) {
          PsiElement declaration = descriptor.getDeclaration();
          if (declaration instanceof XmlFile) {
            declaration = XmlBackedJSClassFactory.getXmlBackedClass((XmlFile)declaration);
          }
          if (declaration instanceof JSClass jsClass) {

            cachedComponentImports.put(jsClass.getName(), jsClass.getQualifiedName());
          }
        }
        super.visitXmlTag(tag);
      }
    });
    return cachedComponentImports;
  }

  @Override
  public boolean isValid() {
    return getNode().getPsi().isValid();
  }

  public static Collection<JSClass> getClasses(XmlFile file) {
    XmlTag rootTag = XmlBackedJSClassFactory.getRootTag(file);
    if (rootTag == null) {
      return Collections.emptyList();
    }
    final Collection<JSClass> result = new ArrayList<>();
    result.add(XmlBackedJSClassFactory.getInstance().getXmlBackedClass(rootTag));
    XmlBackedJSClassProvider provider = XmlBackedJSClassProvider.forFile(file);
    if (provider != null) {
      result.addAll(provider.getChildClasses(file));
    }
    return result;
  }

  public static @Nullable XmlBackedJSClass getContainingComponent(XmlElement element) {
    if (element instanceof XmlTag && isComponentTag((XmlTag)element)) {
      final XmlTag[] subtags = ((XmlTag)element).getSubTags();
      return subtags.length > 0 ? XmlBackedJSClassFactory.getInstance().getXmlBackedClass(subtags[0]) : null;
    }
    XmlTag parentTag = PsiTreeUtil.getParentOfType(element, XmlTag.class);
    if (parentTag != null) {
      return getContainingComponent(parentTag);
    }

    if (element instanceof XmlFile) {
      XmlDocument document = ((XmlFile)element).getDocument();
      element = document != null ? document.getRootTag() : null;
    }
    if (!(element instanceof XmlTag)) return null;
    return XmlBackedJSClassFactory.getInstance().getXmlBackedClass((XmlTag)element);
  }

  @Override
  public XmlTag getParent() {
    return (XmlTag)getNode().getPsi();
  }

  @Override
  public boolean isPhysical() {
    return false;
  }

  @Override
  public boolean isEquivalentTo(final PsiElement element2) {
    return this == element2 ||
           element2 == getContainingFile().getOriginalFile() ||
           element2 instanceof XmlBackedJSClassImpl &&
           getContainingFile().getOriginalFile() == element2.getContainingFile().getOriginalFile();
  }

  @Override
  public PsiElement add(@NotNull PsiElement element) throws IncorrectOperationException {
    if (element instanceof JSFunction || element instanceof JSVarStatement) {
      // TODO if the script tag was just created, we should probably add linebreaks before and after the element

      final JSFile jsFile = createOrGetFirstScriptTag();

      if (jsFile != null) {
        final PsiElement child = jsFile.getLastChild();

        String text;
        if (child instanceof PsiWhiteSpace && (text = child.getText()).contains(CDATA_END)) {
          int cdataAt;
          String marker = CDATA_START;

          if ((cdataAt = text.indexOf(marker)) == -1) {
            element = jsFile.addBefore(element, child);
          }
          else {
            int markerEnd = cdataAt + marker.length();
            ASTNode fromText = JSChangeUtil
              .createJSTreeFromText(getProject(), text.substring(0, markerEnd) + element.getText() + text.substring(markerEnd),
                                    (JSLanguageDialect)element.getContainingFile().getLanguage());
            jsFile.getNode().replaceAllChildrenToChildrenOf(fromText.getTreeParent());
            element = PsiTreeUtil.getParentOfType(jsFile.findElementAt(markerEnd + 1), element.getClass());
          }
        }
        else {
          element = jsFile.add(element);
        }

        CodeStyleManager.getInstance(getProject()).reformatNewlyAddedElement(jsFile.getNode(), element.getNode());
        return element;
      }
    }

    return super.add(element);
  }

  public JSFile createScriptTag() throws IncorrectOperationException {
    throw new IncorrectOperationException();
  }

  @Override
  public PsiElement addBefore(final @NotNull PsiElement element, final PsiElement anchor) throws IncorrectOperationException {
    if (anchor == null) return add(element);
    return anchor.getParent().addBefore(element, anchor);
  }

  @Override
  public PsiElement addAfter(final @NotNull PsiElement element, final PsiElement anchor) throws IncorrectOperationException {
    if (anchor == null) return add(element);
    return anchor.getParent().addAfter(element, anchor);
  }

  public @Nullable JSFile findFirstScriptTag() {
    final Ref<JSFile> result = new Ref<>();
    processInjectedFiles(jsFile -> {
      result.set(jsFile);
      return false;
    });
    return result.get();
  }

  public JSFile createOrGetFirstScriptTag() throws IncorrectOperationException {
    JSFile jsFile = findFirstScriptTag();

    if (jsFile == null) {
      jsFile = createScriptTag();
    }

    return jsFile;
  }

  public static boolean isComponentTag(XmlTag tag) {
    return COMPONENT_TAG_NAME.equals(tag.getLocalName()) &&
           FlexSupportLoader.isLanguageNamespace(tag.getNamespace()) &&
           !(tag.getParent() instanceof XmlDocument);
  }

  protected static boolean isInsideTag(final XmlTag tag, final Condition<? super XmlTag> tagCondition) {
    if (tag == null) return false;

    XmlTag parent = tag;
    while ((parent = parent.getParentTag()) != null) {
      if (tagCondition.value(parent)) {
        return true;
      }
    }
    return false;
  }

  /**
   * while globally resolving a reference from the injected context, all the injected file may become invalid
   *
   * @deprecated this is a hack to force injected files invalidation
   */
  @ApiStatus.Internal
  @Deprecated
  public static void syncInjectedFiles(@NotNull XmlFile file) {
    XmlBackedJSClass jsClass = XmlBackedJSClassFactory.getXmlBackedClass(file);
    if (jsClass != null) {
      jsClass.visitInjectedFiles((rootTag, file1) -> {
      });
    }
  }

  private static void getLanguagesToInjectStatic(@NotNull MultiHostRegistrar registrar, @NotNull PsiElement host) {
    new MxmlLanguageInjector().getLanguagesToInject(registrar, host);
  }

  public static class InjectedScriptsVisitor implements PsiElementProcessor {
    private final XmlBackedJSClassProvider myProvider;
    private final boolean myVisitAttributes;
    private final XmlTag myRootTag;
    private final boolean myVisitInnerComponents;
    private final InjectedFileVisitor myVisitor;
    private final Processor<? super XmlTag> myXmlTagProcessor;
    private final boolean myIsPhysical; // while indices are built file is not physical, so we can't use injection utils

    public InjectedScriptsVisitor(XmlTag rootTag,
                                  @Nullable XmlBackedJSClassProvider provider,
                                  boolean visitAttributes,
                                  boolean visitInnerComponents,
                                  InjectedFileVisitor visitor,
                                  Processor<? super XmlTag> processor,
                                  boolean physical) {
      myProvider = provider;
      myVisitAttributes = visitAttributes;
      myRootTag = rootTag;
      myVisitInnerComponents = visitInnerComponents;
      myVisitor = visitor;
      myXmlTagProcessor = processor;
      myIsPhysical = physical;
    }

    public InjectedScriptsVisitor(final XmlTag rootTag,
                                  @Nullable XmlBackedJSClassProvider provider,
                                  boolean visitAttributes,
                                  boolean visitInnerComponents,
                                  final InjectedFileVisitor visitor, boolean physical) {
      this(rootTag, provider, visitAttributes, visitInnerComponents, visitor, new InjectingProcessor(visitor, rootTag, physical),
           physical);
    }

    public void go() {
      execute(myRootTag);
    }

    @Override
    public boolean execute(final @NotNull PsiElement element) {
      if (element instanceof XmlTag tag) {

        if (myProvider == null || myProvider.isScriptTag(tag)) {
          final XmlAttribute src = tag.getAttribute(SOURCE_ATTR);

          if (src != null) {
            if (myIsPhysical) {
              PsiFile file = FileReferenceUtil.findFile(src.getValueElement());
              if (file instanceof JSFile) {
                file.putUserData(JSResolveUtil.contextKey, tag);
                myVisitor.visit(myRootTag, (JSFile)file);
              }
            }
            else {
              // just ignore if non-physical
            }
          }
          else {
            myXmlTagProcessor.process(tag);
          }
        }
        if (isComponentTag(tag)) {
          if (myVisitInnerComponents) {
            new InjectedScriptsVisitor(tag, myProvider, myVisitAttributes, true, myVisitor, myXmlTagProcessor, myIsPhysical)
              .goFromChildren();
          }
        }
        else {
          tag.processElements(this, null);
        }
      }
      if (myVisitAttributes && element instanceof XmlAttribute) {
        XmlAttributeValue value = ((XmlAttribute)element).getValueElement();
        if (value != null) {
          if (myIsPhysical) {
            InjectedLanguageManager manager = InjectedLanguageManager.getInstance(value.getProject());
            manager.enumerate(value, (injectedPsi, places) -> {
              if (places.get(0).getHost() instanceof XmlAttributeValue && injectedPsi instanceof JSFile) {
                myVisitor.visit(myRootTag, (JSFile)injectedPsi);
              }
            });
          }
          else {
            getLanguagesToInjectStatic(new MyRegistrar(myRootTag, myVisitor), value);
          }
        }
      }
      return true;
    }

    private void goFromChildren() {
      myRootTag.processElements(this, null);
    }

    public static final class InjectingProcessor implements Processor<XmlTag> {
      private final InjectedFileVisitor myVisitor;
      private final XmlTag myRootTag;
      private final boolean myPhysical;

      public InjectingProcessor(InjectedFileVisitor visitor, XmlTag rootTag, boolean isPhysical) {
        myVisitor = visitor;
        myRootTag = rootTag;
        myPhysical = isPhysical;
      }

      @Override
      public boolean process(XmlTag tag) {
        if (myPhysical) {
          JSResolveUtil.processInjectedFileForTag(tag, new ActionScriptResolveUtil.JSInjectedFilesVisitor() {
            @Override
            protected void process(final JSFile file) {
              myVisitor.visit(myRootTag, file);
            }
          });
        }
        else {
          for (XmlTagChild child : tag.getValue().getChildren()) {
            if (child instanceof XmlText) {
              getLanguagesToInjectStatic(new MyRegistrar(myRootTag, myVisitor), child);
            }
          }
        }
        return true;
      }
    }

    public static final class MyRegistrar implements MultiHostRegistrar {
      private boolean myIsECMAScript;
      private final XmlTag myRootTag;
      private final InjectedFileVisitor myVisitor;
      private StringBuilder myOutChars;
      private PsiLanguageInjectionHost myHost;
      @SuppressWarnings("rawtypes")
      private Map<Key, Object> myUserData;

      public MyRegistrar(XmlTag rootTag, InjectedFileVisitor visitor) {
        myRootTag = rootTag;
        myVisitor = visitor;
      }

      @Override
      public @NotNull MultiHostRegistrar startInjecting(@NotNull Language language) {
        myIsECMAScript = language.isKindOf(FlexSupportLoader.ECMA_SCRIPT_L4);
        myOutChars = new StringBuilder();
        return this;
      }

      @Override
      public @NotNull MultiHostRegistrar addPlace(@NonNls @Nullable String prefix,
                                                  @NonNls @Nullable String suffix,
                                                  @NotNull PsiLanguageInjectionHost host,
                                                  @NotNull TextRange rangeInsideHost) {
        myHost = host;
        if (!myIsECMAScript) {
          return this;
        }

        TextRange hostTextRange = host.getTextRange();
        if (!hostTextRange.contains(rangeInsideHost.shiftRight(hostTextRange.getStartOffset()))) {
          throw new IllegalArgumentException(
            "rangeInsideHost must lie within host text range. rangeInsideHost:" + rangeInsideHost + "; host textRange:" +
            hostTextRange);
        }

        if (prefix == null) prefix = "";
        if (suffix == null) suffix = "";
        myOutChars.append(prefix);
        LiteralTextEscaper<? extends PsiLanguageInjectionHost> textEscaper = host.createLiteralTextEscaper();
        TextRange relevantRange = textEscaper.getRelevantTextRange().intersection(rangeInsideHost);
        if (relevantRange != null) {
          textEscaper.decode(relevantRange, myOutChars);
        }
        myOutChars.append(suffix);
        return this;
      }

      @Override
      public @NotNull <T> MultiHostRegistrar putInjectedFileUserData(@NotNull Key<T> key, @Nullable T data) {
        if (myUserData == null) {
          myUserData = new HashMap<>();
        }
        if (data == null)
          myUserData.remove(key);
        else
          myUserData.put(key, data);
        return this;
      }

      @Override
      public void doneInjecting() {
        myIsECMAScript = false;
        if (StringUtil.isNotEmpty(myOutChars.toString())) {
          ASTNode node =
            JSChangeUtil.createJSTreeFromText(myRootTag.getProject(), myOutChars.toString(), FlexSupportLoader.ECMA_SCRIPT_L4);
          PsiFile file = node.getPsi().getContainingFile();
          file.putUserData(FileContextUtil.INJECTED_IN_ELEMENT,
                           SmartPointerManager.getInstance(file.getProject()).createSmartPsiElementPointer(myHost));
          if (myUserData != null && !myUserData.isEmpty()) {
            //noinspection rawtypes
            for (Map.Entry<Key, Object> userData : myUserData.entrySet()) {
              //noinspection unchecked
              file.putUserData(userData.getKey(), userData.getValue());
            }
          }
          if (file instanceof JSFile) {
            myVisitor.visit(myRootTag, (JSFile)file);
          }
        }
      }
    }
  }
}
