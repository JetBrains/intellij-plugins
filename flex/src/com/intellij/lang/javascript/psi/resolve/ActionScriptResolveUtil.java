package com.intellij.lang.javascript.psi.resolve;

import com.intellij.codeInsight.completion.CompletionUtilCoreImpl;
import com.intellij.javascript.flex.index.ActionScriptNameIndex;
import com.intellij.javascript.flex.resolve.ActionScriptImportHandler;
import com.intellij.javascript.flex.resolve.ActionScriptResolveProcessor;
import com.intellij.javascript.flex.resolve.ActionScriptSinkResolveProcessor;
import com.intellij.lang.ASTNode;
import com.intellij.lang.actionscript.ActionScriptElementTypes;
import com.intellij.lang.actionscript.ActionScriptTokenSets;
import com.intellij.lang.actionscript.psi.ActionScriptConditionalCompileBlock;
import com.intellij.lang.actionscript.psi.ActionScriptPsiImplUtil;
import com.intellij.lang.actionscript.psi.impl.ActionScriptFunctionImpl;
import com.intellij.lang.actionscript.psi.impl.ActionScriptVariableImpl;
import com.intellij.lang.ecmascript6.resolve.ES6PsiUtil;
import com.intellij.lang.javascript.DialectDetector;
import com.intellij.lang.javascript.DialectOptionHolder;
import com.intellij.lang.javascript.JSElementTypes;
import com.intellij.lang.javascript.JSTokenTypes;
import com.intellij.lang.javascript.StubIndexSupport;
import com.intellij.lang.javascript.dialects.JSDialectSpecificHandlersFactory;
import com.intellij.lang.javascript.flex.ActionScriptDialectDetector;
import com.intellij.lang.javascript.flex.ActionScriptPsiExtensions;
import com.intellij.lang.javascript.flex.AnnotationBackedDescriptor;
import com.intellij.lang.javascript.flex.FlexSupportLoader;
import com.intellij.lang.javascript.flex.JSResolveHelper;
import com.intellij.lang.javascript.flex.XmlBackedJSClassImpl;
import com.intellij.lang.javascript.index.JSIndexKeys;
import com.intellij.lang.javascript.index.JSPackageIndexInfo;
import com.intellij.lang.javascript.index.JSPackageIndexSupport;
import com.intellij.lang.javascript.index.JSTypeEvaluateManager;
import com.intellij.lang.javascript.psi.ActionScriptTypeUtils;
import com.intellij.lang.javascript.psi.JSArgumentList;
import com.intellij.lang.javascript.psi.JSBinaryExpression;
import com.intellij.lang.javascript.psi.JSBlockStatement;
import com.intellij.lang.javascript.psi.JSCallExpression;
import com.intellij.lang.javascript.psi.JSDefinitionExpression;
import com.intellij.lang.javascript.psi.JSElement;
import com.intellij.lang.javascript.psi.JSExpression;
import com.intellij.lang.javascript.psi.JSExpressionCodeFragment;
import com.intellij.lang.javascript.psi.JSExpressionStatement;
import com.intellij.lang.javascript.psi.JSFile;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSFunctionExpression;
import com.intellij.lang.javascript.psi.JSFunctionItem;
import com.intellij.lang.javascript.psi.JSNamedElement;
import com.intellij.lang.javascript.psi.JSNewExpression;
import com.intellij.lang.javascript.psi.JSParameterItem;
import com.intellij.lang.javascript.psi.JSParenthesizedExpression;
import com.intellij.lang.javascript.psi.JSProperty;
import com.intellij.lang.javascript.psi.JSPsiElementBase;
import com.intellij.lang.javascript.psi.JSQualifiedName;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.JSThisExpression;
import com.intellij.lang.javascript.psi.JSType;
import com.intellij.lang.javascript.psi.JSTypeUtils;
import com.intellij.lang.javascript.psi.JSVariable;
import com.intellij.lang.javascript.psi.StubSafe;
import com.intellij.lang.javascript.psi.e4x.JSE4XNamespaceReference;
import com.intellij.lang.javascript.psi.ecma6.TypeScriptEnum;
import com.intellij.lang.javascript.psi.ecmal4.JSAttribute;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeListOwner;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeNameValuePair;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSGenericSignature;
import com.intellij.lang.javascript.psi.ecmal4.JSImportStatement;
import com.intellij.lang.javascript.psi.ecmal4.JSIncludeDirective;
import com.intellij.lang.javascript.psi.ecmal4.JSNamespaceDeclaration;
import com.intellij.lang.javascript.psi.ecmal4.JSPackage;
import com.intellij.lang.javascript.psi.ecmal4.JSPackageStatement;
import com.intellij.lang.javascript.psi.ecmal4.JSQualifiedNamedElement;
import com.intellij.lang.javascript.psi.ecmal4.JSReferenceList;
import com.intellij.lang.javascript.psi.ecmal4.JSReferenceListMember;
import com.intellij.lang.javascript.psi.ecmal4.JSSuperExpression;
import com.intellij.lang.javascript.psi.ecmal4.JSUseNamespaceDirective;
import com.intellij.lang.javascript.psi.ecmal4.XmlBackedJSClass;
import com.intellij.lang.javascript.psi.ecmal4.XmlBackedJSClassFactory;
import com.intellij.lang.javascript.psi.ecmal4.impl.JSPackageWrapper;
import com.intellij.lang.javascript.psi.impl.JSFunctionImpl;
import com.intellij.lang.javascript.psi.impl.JSPsiElementFactory;
import com.intellij.lang.javascript.psi.impl.JSPsiImplUtils;
import com.intellij.lang.javascript.psi.impl.JSReferenceExpressionImpl;
import com.intellij.lang.javascript.psi.impl.JSVariableBaseImpl;
import com.intellij.lang.javascript.psi.jsdoc.JSDocTagType;
import com.intellij.lang.javascript.psi.stubs.impl.JSImplicitElementImpl;
import com.intellij.lang.javascript.psi.types.JSAnyType;
import com.intellij.lang.javascript.psi.types.JSContext;
import com.intellij.lang.javascript.psi.types.JSNamedTypeFactory;
import com.intellij.lang.javascript.psi.types.JSStringLiteralTypeImpl;
import com.intellij.lang.javascript.psi.types.JSTypeParser;
import com.intellij.lang.javascript.psi.types.JSTypeSource;
import com.intellij.lang.javascript.psi.types.JSTypeSourceFactory;
import com.intellij.lang.javascript.psi.types.evaluable.JSCustomElementType;
import com.intellij.lang.javascript.psi.util.JSUtils;
import com.intellij.lang.typescript.BasicTypeScriptElementTypes;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Pair;
import com.intellij.openapi.util.Ref;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiCodeFragment;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiErrorElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiLanguageInjectionHost;
import com.intellij.psi.PsiNamedElement;
import com.intellij.psi.PsiWhiteSpace;
import com.intellij.psi.ResolveResult;
import com.intellij.psi.ResolveState;
import com.intellij.psi.impl.source.PsiFileImpl;
import com.intellij.psi.scope.PsiScopeProcessor;
import com.intellij.psi.search.GlobalSearchScope;
import com.intellij.psi.stubs.StubElement;
import com.intellij.psi.tree.TokenSet;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.psi.util.PsiUtilCore;
import com.intellij.psi.xml.XmlAttribute;
import com.intellij.psi.xml.XmlAttributeValue;
import com.intellij.psi.xml.XmlElement;
import com.intellij.psi.xml.XmlFile;
import com.intellij.psi.xml.XmlTag;
import com.intellij.psi.xml.XmlText;
import com.intellij.util.ConstantFunction;
import com.intellij.util.Function;
import com.intellij.util.ObjectUtils;
import com.intellij.util.ProcessingContext;
import com.intellij.util.containers.ContainerUtil;
import com.intellij.util.text.StringTokenizer;
import com.intellij.xml.XmlElementDescriptor;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NonNls;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.intellij.lang.javascript.documentation.JSDocumentationUtils.doCapitalizeCommentTypeIfNeeded;
import static com.intellij.lang.javascript.psi.JSCommonTypeNames.ANY_TYPE;
import static com.intellij.lang.javascript.psi.JSCommonTypeNames.ARGUMENTS_TYPE_NAME;
import static com.intellij.lang.javascript.psi.JSCommonTypeNames.ARRAY_CLASS_NAME;
import static com.intellij.lang.javascript.psi.JSCommonTypeNames.BOOLEAN_CLASS_NAME;
import static com.intellij.lang.javascript.psi.JSCommonTypeNames.FUNCTION_CLASS_NAMES;
import static com.intellij.lang.javascript.psi.JSCommonTypeNames.NUMBER_CLASS_NAME;
import static com.intellij.lang.javascript.psi.JSCommonTypeNames.OBJECT_CLASS_NAME;
import static com.intellij.lang.javascript.psi.JSCommonTypeNames.STRING_CLASS_NAME;
import static com.intellij.lang.javascript.psi.JSCommonTypeNames.STRING_TYPE_NAME;
import static com.intellij.lang.javascript.psi.JSCommonTypeNames.VECTOR_CLASS_NAME;
import static com.intellij.lang.javascript.psi.JSCommonTypeNames.VOID_TYPE_NAME;
import static com.intellij.lang.javascript.psi.JSCommonTypeNames.XML_CLASS_NAME;
import static com.intellij.lang.javascript.psi.JSCommonTypeNames.XML_LIST_CLASS_NAME;

/**
 * See com.intellij.javascript.flex.resolve.ActionScriptFlexResolveUtil
 */
public final class ActionScriptResolveUtil {
  public static final String EXCLUDE_CLASS_METADATA = "ExcludeClass";
  public static final String FLASH_UTILS_PROXY = "flash.utils.Proxy";
  private static final String BINDABLE_ATTR_NAME = "Bindable";

  @ApiStatus.Internal
  public enum AssignableTypeStatus {
    OK,
    LANG_IMPLICIT_COERCION,
    COMPILE_TIME_FAIL
  }

  public static boolean tryResolveImports(final PsiScopeProcessor processor, PsiNamedElement parent, @NotNull PsiElement place) {
    if (!isAdequatePlaceForImport(parent, place, processor)) return true;

    final JSImportHandler importHandler = JSDialectSpecificHandlersFactory.forElement(parent).getImportHandler();
    return importHandler.importClass(processor, parent);
  }

  public static boolean isAdequatePlaceForImport(final PsiNamedElement parent, @NotNull PsiElement place, final PsiScopeProcessor processor) {
    PsiFile containingFile = parent.getContainingFile();
    if (containingFile instanceof JSFile && !containingFile.getLanguage().isKindOf(FlexSupportLoader.ECMA_SCRIPT_L4)) {
      return false;
    }

    if (processor instanceof JSResolveProcessorEx processorEx && processorEx.isForceImportsForPlace()) return true;

    if (place instanceof JSReferenceExpression) {
      final PsiElement placeParent = place.getParent();

      if (placeParent instanceof JSReferenceExpression) {
        final PsiElement currentParent = JSResolveUtil.getTopReferenceParent(placeParent);

        if (isSelfReference(currentParent, place) ||
            currentParent instanceof JSReferenceListMember ||
            currentParent instanceof JSReferenceList
           ) {
          return false;
        }
      }
    }
    else if (place instanceof JSDocTagType ||
             place instanceof JSAttributeNameValuePair ||
             place instanceof XmlAttributeValue ||
             place instanceof XmlTag
    ) {
      // further conditions to come
    }
    else if (!(place instanceof JSFile)) {
      for (JSResolveHelper helper : JSResolveHelper.EP_NAME.getExtensionList()) {
        if (helper.isAdequatePlaceForImport(place)) return true;
      }
      return false;
    }

    return true;
  }

  public static boolean isSelfReference(@NotNull PsiElement element) {
    return isSelfReference(element.getParent(), element);
  }

  /**
   * ActionScript variant of {@link JSResolveUtil#isSelfReference(PsiElement, PsiElement)}.
   */
  public static boolean isSelfReference(final PsiElement currentParent, PsiElement elt) {
    if (JSResolveUtil.isSelfReference(currentParent, elt)) return true;
    return currentParent instanceof JSPackageStatement && ((JSPackageStatement)currentParent).getNameIdentifier() == elt ||
           currentParent instanceof JSNamespaceDeclaration && ((JSNamespaceDeclaration)currentParent).getNameIdentifier() == elt ||
           currentParent instanceof ActionScriptVariableImpl && ((JSVariable)currentParent).getNameIdentifier() == elt;
  }
  public static final String AS3_NAMESPACE = "AS3";

  private static final @NonNls String SCRIPT_TAG_NAME = "Script";
  public static final String ADD_EVENT_LISTENER_METHOD  = "addEventListener";
  public static final String REMOVE_EVENT_LISTENER_METHOD  = "removeEventListener";

  private static final List<Class<? extends JSElement>> ANONYMOUS_EVENT_LISTENER_CLASSES = Arrays
    .asList(JSFunctionExpression.class, JSParenthesizedExpression.class, JSCallExpression.class, JSExpressionStatement.class, JSFile.class);


  // ActionScript specific
  private static final TokenSet mainDeclaredElementTokenSet = TokenSet.orSet(
    TokenSet.create(
      ActionScriptElementTypes.ACTIONSCRIPT_CLASS, ActionScriptElementTypes.ACTIONSCRIPT_FUNCTION,
      ActionScriptElementTypes.NAMESPACE_DECLARATION),
    BasicTypeScriptElementTypes.VAR_STATEMENTS);

  public static final @NonNls String FLASH_EVENTS_IEVENT_DISPATCHER = "flash.events.IEventDispatcher";

  public static boolean isAnonymousEventHandlerTag(JSFile jsFile) {
      PsiElement context = jsFile.getContext();
      return context instanceof XmlText && !SCRIPT_TAG_NAME.equals(((XmlTag)context.getParent()).getLocalName());
    }

  public static boolean isAnonymousEventHandlerAttribute(JSFile jsFile) {
      PsiElement context = jsFile.getContext();
      return context instanceof XmlAttributeValue;
    }

  public static boolean isAnonymousEventHandler(JSFunctionExpression expr) {
    JSFile file = (JSFile)iterateUp(expr, ANONYMOUS_EVENT_LISTENER_CLASSES);
    return file != null && (isAnonymousEventHandlerTag(file) || isAnonymousEventHandlerAttribute(file));
  }

  public static boolean isInsideAnonymousEventHandler(PsiElement element) {
    return computeIfInsideAnonymousEventHandler(element, new ConstantFunction<JSFunctionExpression, Object>(Boolean.TRUE)) != null;
  }

  public static @Nullable
  <T> T computeIfInsideAnonymousEventHandler(PsiElement psiElement,
                                             Function<? super JSFunctionExpression, ? extends T> function) {
    while(psiElement instanceof JSExpression) {
      psiElement = psiElement.getParent();
    }
    if (psiElement instanceof JSArgumentList) {
      JSExpression methodExpression = ((JSCallExpression)psiElement.getParent()).getMethodExpression();
      if (methodExpression instanceof JSParenthesizedExpression) {
        methodExpression = ((JSParenthesizedExpression)methodExpression).getInnerExpression();
      }
      if (methodExpression instanceof JSFunctionExpression &&
          isAnonymousEventHandler((JSFunctionExpression)methodExpression)) {
        return function.fun((JSFunctionExpression)methodExpression);
      }
    }
    return null;
  }

  private static @Nullable PsiElement iterateUp(PsiElement element, List<Class<? extends JSElement>> classes) {
    Iterator<Class<? extends JSElement>> i = classes.iterator();
    while (i.hasNext()) {
      if (element == null || !i.next().isInstance(element)) {
        return null;
      }
      if (i.hasNext()) {
        element = element.getParent();
      }
    }
    return element;
  }

  public static <E extends PsiElement> void processIncludedFiles(TokenSet filter,
                                                                 final JSFile file,
                                                                 final List<? super E> result,
                                                                 final Collection<? super JSFile> visited) {
    if (visited.contains(file)) {
      return;
    }
    visited.add(file);
    for (PsiElement element : JSResolveUtil.getStubbedChildren(file, filter)) {
      if (element instanceof JSIncludeDirective) {
        PsiFile includedFile = ((JSIncludeDirective)element).resolveFile();
        if (includedFile instanceof JSFile) {
          processIncludedFiles(filter, (JSFile)includedFile, result, visited);
        }
      }
      else {
        result.add((E)element);
      }
    }
  }

  public static boolean isImplicitlyDeclaringEventDispatcher(JSAttributeList attributeList) {
    return ActionScriptPsiImplUtil.getAttributesByName(attributeList, "Bindable").length != 0;
  }

  public static String replaceInternalName(String name) {
    return JSResolveUtil.VECTOR$OBJECT_TYPE_NAME.equals(name) ? VECTOR_CLASS_NAME : name;
  }

  public static boolean checkProcessFunctionPreconditions(@NotNull JSFunction function,
                                                          @NotNull PsiScopeProcessor processor,
                                                          @NotNull ResolveState state,
                                                          @NotNull PsiElement place) {

    if (!Boolean.TRUE.equals(state.get(XmlBackedJSClass.PROCESS_XML_BACKED_CLASS_MEMBERS_HINT)) &&
        weShouldSkipResolveBecauseOfImplicitClass(function)
      ) {
      return true;
    }

    // similar in JSClassBase.processDeclarations()
    final boolean resolvingNewExpressionInOtherASClass = ActionScriptDialectDetector.isActionScript(function.getContainingFile()) &&
                                                         processor instanceof JSResolveProcessorEx processorEx &&
                                                         processorEx.isTypeContext() &&
                                                         (place instanceof JSReferenceExpression) &&
                                                         (place.getParent() instanceof JSNewExpression) &&
                                                         getClassOfContext(place) != getClassOfContext(function);
    if (resolvingNewExpressionInOtherASClass && function.isConstructor()) {
      return true;
    }

    return false;
  }

  public static boolean hasExcludeClassMetadata(final @NotNull JSAttributeListOwner attributeListOwner) {
    final JSAttributeList attributeList = attributeListOwner.getAttributeList();
    return ActionScriptPsiImplUtil.findAttributeByName(attributeList, EXCLUDE_CLASS_METADATA) != null;
  }

  public static boolean processMetaAttributesForClass(final PsiElement jsClass,
                                                      final MetaDataProcessor processor) {
    return processMetaAttributesForClass(jsClass, processor, true);
  }

  public static boolean processMetaAttributesForClass(final PsiElement jsClass,
                                                      final MetaDataProcessor processor,
                                                      boolean withIncludedFiles) {
    return doProcessMetaAttributesForClass(jsClass, processor, null, true, withIncludedFiles);
  }

  private static boolean doProcessMetaAttributesForClass(final PsiElement jsClass,
                                                         final MetaDataProcessor processor,
                                                         PsiElement lastParent,
                                                         boolean forward,
                                                         boolean withIncludedFiles) {
    if (jsClass instanceof JSClass) {
      if (OBJECT_CLASS_NAME.equals((((JSClass)jsClass).getQualifiedName()))) return true;
      final PsiElement[] elements = JSResolveUtil.getStubbedChildren(jsClass.getContext(), ActionScriptTokenSets.OUR_STUBBED_FILTER);
      int ind = elements.length - 1;
      while(ind >=0 && elements[ind] != jsClass) --ind;
      -- ind;


      while(ind >= 0) {
        final PsiElement current = elements[ind];

        if (current instanceof JSIncludeDirective) {
          if (withIncludedFiles && !processIncludeDirective(processor, jsClass, (JSIncludeDirective)current, false)) return false;
          --ind;
        } else {
          break;
        }
      }

      final JSAttributeList attributeList = ((JSClass)jsClass).getAttributeList();
      if (attributeList != null) {
        if (!processAttributeList(processor, jsClass, attributeList, true, withIncludedFiles)) return false;
      }
    }

    final PsiElement[] elements = JSResolveUtil.getStubbedChildren(jsClass, ActionScriptTokenSets.OUR_STUBBED_FILTER);
    Ref<PsiElement> continuePassElement = new Ref<>();

    for(int i = forward ?  0 : elements.length - 1; i < elements.length && i >= 0; i += (forward ? 1:-1)) {
      PsiElement el = elements[i];

      if (el instanceof JSIncludeDirective) {
        if (withIncludedFiles && !processIncludeDirective(processor, lastParent, (JSIncludeDirective)el, forward)) return false;
      } else if (el instanceof JSAttributeList /*&& lastParent != null*/) {
        if (!processAttributeList(processor, lastParent, (JSAttributeList)el, forward, withIncludedFiles)) return false;
      } else {
        continuePassElement.set(null);
        if (!processor.handleOtherElement(el, jsClass, continuePassElement)) return false;
        PsiElement nextEl = continuePassElement.get();

        if (nextEl instanceof JSAttributeListOwner) {
          JSAttributeList attributeList = ((JSAttributeListOwner)nextEl).getAttributeList();

          if (attributeList != null) {
            if (!processAttributeList(processor, nextEl, attributeList, forward, withIncludedFiles)) return false;
          }
        }

      }
    }
    return true;
  }

  private static boolean processIncludeDirective(final MetaDataProcessor processor, final PsiElement lastParent,
                                                 final JSIncludeDirective el, boolean forward) {
    final PsiFile file = el.resolveFile();

    if (file instanceof JSFile) {
      if(!doProcessMetaAttributesForClass(file, processor, lastParent, forward, true)) return false;
    }

    return true;
  }


  public static boolean processAttributeList(final MetaDataProcessor processor, final PsiElement el,
                                             final JSAttributeList attributeList, boolean forward, boolean withIncludedFiles) {
    final PsiElement[] elements = JSResolveUtil.getStubbedChildren(attributeList, ActionScriptTokenSets.OUR_STUBBED_FILTER);
    for(int i = forward ?  0 : elements.length - 1; i < elements.length && i >= 0; i += (forward ? 1:-1)) {
      final PsiElement cur = elements[i];

      if (cur instanceof JSIncludeDirective) {
        if (withIncludedFiles && !processIncludeDirective(processor, el, (JSIncludeDirective)cur, forward)) return false;
      } else if (cur instanceof JSAttribute) {
        if (!processor.process((JSAttribute)cur)) return false;
      } else if (cur instanceof JSNamedElement) {
        break;
      }
    }

    if (!processor.handleOtherElement(attributeList, el, null)) return false;

    return true;
  }

  public static boolean fieldIsImplicitAccessorMethod(JSFunction fun, JSVariable var) {
    if (!fun.isGetProperty() && !fun.isSetProperty()) return false;
    PsiElement funParent = findParent(fun);
    if (!(funParent instanceof JSClass) || !((JSClass)funParent).isInterface()) return false;
    PsiElement parent = findParent(var);
    if (!(parent instanceof JSClass clazz)) return false;

    JSAttributeList attributeList = var.getAttributeList();
    if (attributeList == null || attributeList.getAccessType() != JSAttributeList.AccessType.PUBLIC) return false;

    if(ActionScriptPsiImplUtil.findAttributeByName(attributeList, BINDABLE_ATTR_NAME) == null) {
      JSAttributeList clazzAttributeList = clazz.getAttributeList();
      if (ActionScriptPsiImplUtil.findAttributeByName(clazzAttributeList, BINDABLE_ATTR_NAME) == null) return false;
    }

    for(JSClass c: clazz.getImplementedInterfaces()) {
      if (c == funParent) return true;
    }

    return false;
  }

  public static boolean weShouldSkipResolveBecauseOfImplicitClass(PsiElement elt) {
    if (elt == null) return false;
    PsiElement responsibleElement = elt instanceof JSFile ? elt:elt.getParent();
    return responsibleElement instanceof JSFile &&
           ActionScriptDialectDetector.isActionScript(responsibleElement) &&
           responsibleElement.getContext() != null;
  }

  public static String findPackageForMxml(final PsiElement expression) {
    String s = null;
    final PsiFile containingFile = expression.getContainingFile();

    if (containingFile.getLanguage() == FlexSupportLoader.ECMA_SCRIPT_L4 && containingFile.getContext() != null) {
      final PsiFile contextContainingFile = containingFile.getContext().getContainingFile();
      VirtualFile file = contextContainingFile.getOriginalFile().getVirtualFile();

      s = JSResolveUtil.getExpectedPackageNameFromFile(file, containingFile.getProject());
    }
    return s;
  }

  // ActionScript specific
  public static @Nullable JSNamedElement findMainDeclaredElement(@NotNull PsiFileImpl file) {
    if (!ActionScriptDialectDetector.isActionScript(file)) return null;
    JSNamedElement mainDeclaredElement = null;
    final StubElement<?> stub = file.getStub();

    if (stub != null) {
      StubElement<?> packageStub = stub.findChildStubByElementType(ActionScriptElementTypes.PACKAGE_STATEMENT);
      if (packageStub != null) {
        StubElement<?> qualifiedElement = packageStub.findChildStubByElementType(ActionScriptElementTypes.ACTIONSCRIPT_CLASS);
        if (qualifiedElement == null) qualifiedElement = packageStub.findChildStubByElementType(ActionScriptElementTypes.ACTIONSCRIPT_FUNCTION);
        if (qualifiedElement == null) qualifiedElement = packageStub.findChildStubByElementType(ActionScriptElementTypes.NAMESPACE_DECLARATION);
        if (qualifiedElement == null) {
          qualifiedElement = packageStub.findChildStubByElementType(JSElementTypes.VAR_STATEMENT);
          if (qualifiedElement != null) qualifiedElement = qualifiedElement.findChildStubByElementType(
            ActionScriptElementTypes.ACTIONSCRIPT_VARIABLE);
        }

        if (qualifiedElement != null) mainDeclaredElement = (JSNamedElement)qualifiedElement.getPsi();
      }
    }
    else {
      JSPackageStatement statement = file.findChildByClass(JSPackageStatement.class);
      if (statement != null) {
        ASTNode node = statement.getNode().findChildByType(mainDeclaredElementTokenSet);
        if (node != null) {
          if (node.getElementType() == JSElementTypes.VAR_STATEMENT) {
            node = node.findChildByType(ActionScriptElementTypes.ACTIONSCRIPT_VARIABLE);
          }
        }
        if (node != null) mainDeclaredElement = (JSNamedElement)node.getPsi();
      }
    }
    return mainDeclaredElement;
  }

  public static boolean isSpecialCallResolveCaseEcmaScript(PsiElement place, PsiElement lastParent) {
    return lastParent instanceof JSCallExpression &&
           place instanceof JSReferenceExpression &&
           ((JSCallExpression)lastParent).getMethodExpression() == place &&
           ((JSReferenceExpression)place).getQualifier() == null &&
           lastParent.getContainingFile().getLanguage().isKindOf(FlexSupportLoader.ECMA_SCRIPT_L4);
  }

  public static boolean isFileLocalSymbol(PsiElement element) {
    if (element instanceof XmlBackedJSClass) {
      return false;
    }

    JSPackageStatement packageStatement = PsiTreeUtil.getContextOfType(element, JSPackageStatement.class, false);
    if (packageStatement != null) {
      return false;
    }

    PsiFile file = element.getContainingFile();
    if (!(file instanceof JSFile)) {
      return false;
    }

    if (file.getLanguage() != FlexSupportLoader.ECMA_SCRIPT_L4) {
      // decompiled file
      return false;
    }

    if (file.getContext() != null) {
      // injected file
      return false;
    }

    String qName = element instanceof JSQualifiedNamedElement ? ((JSQualifiedNamedElement)element).getQualifiedName() : null;
    JSAttributeList attrList = element instanceof JSAttributeListOwner ? ((JSAttributeListOwner)element).getAttributeList() : null;

    if (attrList != null) {
      if (attrList.getExplicitAccessType() == JSAttributeList.AccessType.PUBLIC) {
        return !attrList.hasModifier(JSAttributeList.ModifierType.NATIVE) && (qName == null || qName.indexOf('.') == -1);
      }

      if (ActionScriptPsiImplUtil.getNamespace(attrList) != null || qName != null && qName.indexOf('.') != -1) {
        return false;
      }
      //if (attrList.getAccessType() != JSAttributeList.AccessType.PUBLIC && attrList.getNamespace() == null) {
      //  return true;
      //}
    }
    return true;
  }

  /** _expectedType = _type */
  @ApiStatus.Internal
  @Deprecated
  public static AssignableTypeStatus isAssignableTypeStatus(final @NonNls String _expectedType, @NonNls String _type, @Nullable PsiElement context) {
    final String expectedType = doCapitalizeCommentTypeIfNeeded(stripTypeDecorations(_expectedType));
    final String type = doCapitalizeCommentTypeIfNeeded(stripTypeDecorations(_type));

    if ((expectedType != null && hasMultipleOccurenceDelimiters(expectedType)) || (type != null && hasMultipleOccurenceDelimiters(type))) {
      com.intellij.util.text.StringTokenizer
        expectedTypeIterator = new com.intellij.util.text.StringTokenizer(expectedType != null ? expectedType : "", JSType.COMMENT_DELIMITERS);

      while(expectedTypeIterator.hasMoreElements()) {
        String primitiveExpectedType = expectedTypeIterator.nextToken().trim();
        com.intellij.util.text.StringTokenizer typeIterator = new StringTokenizer(type != null ? type : "", JSType.COMMENT_DELIMITERS);

        while(typeIterator.hasMoreElements()) {
          String primitiveType = typeIterator.nextToken().trim();
          AssignableTypeStatus state = isAssignableTypeStatus(primitiveExpectedType, primitiveType, context);
          if (state != AssignableTypeStatus.COMPILE_TIME_FAIL) {
            return state;
          }
        }
      }

      return AssignableTypeStatus.COMPILE_TIME_FAIL;
    }

    if (expectedType == null || expectedType.equals(ANY_TYPE) || expectedType.equals(OBJECT_CLASS_NAME) /*|| expectedType.equals("Class")*/) {
      return AssignableTypeStatus.OK;
    }
    if (expectedType.equals(type)) return AssignableTypeStatus.OK;

    final boolean nonecma = context != null && context.getContainingFile().getLanguage() != FlexSupportLoader.ECMA_SCRIPT_L4;
    if (nonecma && type != null && FUNCTION_CLASS_NAMES.contains(type) && expectedType.startsWith("function")) {
      return AssignableTypeStatus.OK; // TODO
    }

    JSResolveUtil.GenericSignature signature = JSResolveUtil.extractGenericSignature(type);
    JSResolveUtil.GenericSignature expectedSignature = JSResolveUtil.extractGenericSignature(expectedType);
    if (expectedSignature != null && signature != null) {
      return isAssignableTypeStatus(expectedSignature.elementType, signature.elementType, context) == AssignableTypeStatus.OK &&
             expectedSignature.genericType.equals(signature.genericType) ? AssignableTypeStatus.OK : AssignableTypeStatus.COMPILE_TIME_FAIL;
    } else if (expectedSignature != null) {
      if (nonecma && expectedSignature.elementType.equals(type)) return AssignableTypeStatus.OK;
      return ANY_TYPE.equals(type) ? AssignableTypeStatus.OK : AssignableTypeStatus.COMPILE_TIME_FAIL;
    } else if (signature != null) {
      return isAssignableTypeStatus(expectedType, signature.elementType, context);
    }

    if (NUMBER_CLASS_NAME.equals(expectedType) && ("int".equals(type) || "uint".equals(type) )) return AssignableTypeStatus.OK;
    if ("int".equals(expectedType) &&
        (NUMBER_CLASS_NAME.equals(type) ||
         "uint".equals(type)
        )
       ) {
      return AssignableTypeStatus.OK; // compatibility
    }

    if ("uint".equals(expectedType) && ("int".equals(type) || NUMBER_CLASS_NAME.equals(type))) return AssignableTypeStatus.OK;
    if (ARRAY_CLASS_NAME.equals(type)) {
      if(ARGUMENTS_TYPE_NAME.equals(expectedType) || expectedType.startsWith(ARRAY_CLASS_NAME) /*Array[*/ || JSTypeEvaluateManager
        .isArrayType(expectedType)) {
        return AssignableTypeStatus.OK;
      }
    }

    if (ARRAY_CLASS_NAME.equals(expectedType) && JSTypeEvaluateManager.isArrayType(type)) {
      return AssignableTypeStatus.OK;
    }

    if (STRING_CLASS_NAME.equalsIgnoreCase(expectedType)) {
      if (nonecma) {
        if (NUMBER_CLASS_NAME.equalsIgnoreCase(type) || "int".equals(type) || BOOLEAN_CLASS_NAME.equalsIgnoreCase(type)) return AssignableTypeStatus.OK;
      } else {
        if (XML_CLASS_NAME.equals(type) || XML_LIST_CLASS_NAME.equals(type)) return AssignableTypeStatus.OK;
      }
    }

    if (VOID_TYPE_NAME.equals(type)) return AssignableTypeStatus.COMPILE_TIME_FAIL;

    if (BOOLEAN_CLASS_NAME.equalsIgnoreCase(expectedType)) {
      // TODO: not all casts are safe and should produce warnings
      // http://livedocs.adobe.com/flex/3/html/help.html?content=03_Language_and_Syntax_12.html#123332
      /*if (OBJECT_CLASS_NAME.equals(type) ||
          NUMBER_CLASS_NAME.equals(type) ||
          "uint".equals(type) ||
          ARRAY_CLASS_NAME.equals(type) ||
          STRING_CLASS_NAME.equals(type) ||
          "Vector".equals(type) ||
          "int".equals(type)) {*/
      return AssignableTypeStatus.LANG_IMPLICIT_COERCION;
      //}
    }

    if ((XML_CLASS_NAME.equals(expectedType) || XML_LIST_CLASS_NAME.equals(expectedType)) && OBJECT_CLASS_NAME.equals(type)) {
      return AssignableTypeStatus.OK;
    }
    //if (nonecma && BOOLEAN_CLASS_NAME.equals(expectedType) && ARRAY_CLASS_NAME.equals(type)) return true;

    if (ANY_TYPE.equals(type)) return AssignableTypeStatus.OK; // Dynamic cast

    PsiElement typeClass = JSResolveUtil.findType(type, context, !nonecma);

    if (!(typeClass instanceof JSClass)) {
      if (nonecma) {
        final Set<String> visited  = new HashSet<>();
        boolean result = JSTypeEvaluateManager.iterateTypeHierarchyFromBaseTypesIndex(
          context,
          type,
          baseType -> {
            final String qName = JSTypeUtils.getQualifiedNameMatchingType(baseType, false);
            if (qName != null && !visited.contains(qName)) {
              visited.add(qName);
              return !expectedType.equals(qName);
            }
            return true;
          }
        );
        if (!result) return AssignableTypeStatus.OK;
        return checkTypedef(context, expectedType, type);
      }
      return AssignableTypeStatus.COMPILE_TIME_FAIL;
    }

    boolean result = JSResolveUtil.processHierarchy((JSClass)typeClass, jsClass -> !jsClass.getQualifiedName().equals(expectedType), true);

    if (!result) return AssignableTypeStatus.OK;
    return checkTypedef(context, expectedType, type);
  }

  private static AssignableTypeStatus checkTypedef(PsiElement context, String expectedType, String type) {
    JSType typedefType = JSTypeEvaluateManager.getTypedefValue(context, expectedType);
    return typedefType == null ? AssignableTypeStatus.COMPILE_TIME_FAIL : isAssignableTypeStatus(typedefType.getTypeText(), type, context);
  }

  /**
   * @deprecated use {@link JSResolveUtil#isAssignableJSType(JSType, JSType, ProcessingContext)}
   */
  @ApiStatus.Internal
  @Deprecated
  public static boolean isAssignableType(final @NonNls String expectedType, @NonNls String type, @Nullable PsiElement context) {
    if (context == null) return isAssignableTypeStatus(expectedType, type, null) != AssignableTypeStatus.COMPILE_TIME_FAIL;

    return JSResolveUtil.isAssignableType(expectedType, type, context);
  }

  /**
   * @deprecated Use {@link #getQualifiedExpressionJSType} instead.
   */
  @ApiStatus.Internal
  @Deprecated
  @Contract("null, _ -> null")
  public static @Nullable String getQualifiedExpressionType(@Nullable JSExpression expression, final PsiFile containingFile) {
    JSType type = getQualifiedExpressionJSType(expression);
    return type == null ? null : getPresentableType(type, true);
  }

  public static @Nullable String getPresentableType(@Nullable JSType type, boolean resolved) {
    if (type == null) {
      return null;
    }
    if (type instanceof JSStringLiteralTypeImpl) {
      return type.isEcma() || resolved ?
             STRING_CLASS_NAME : STRING_TYPE_NAME;
    }
    return resolved ? type.getResolvedTypeText() : type.getTypeText();
  }

  /**
   * @deprecated ActionScript only
   */
  @ApiStatus.Internal
  @Deprecated
  public static @Nullable JSClass findClassOfQualifier(final JSExpression qualifier, final PsiFile containingFile) {
    final String s = getQualifiedExpressionType(qualifier, containingFile);
    final PsiElement qName = s != null ? ActionScriptResolveUtil.findClassFromNamespace(s, containingFile) : null;
    if (qName instanceof JSClass) return (JSClass)qName;
    return null;
  }

  /**
   * @deprecated ActionScript only
   */
  @ApiStatus.Internal
  @Deprecated
  @Contract("null -> null")
  public static @Nullable JSType getQualifiedExpressionJSType(@Nullable JSExpression expression) {
    if (expression != null) {
      JSType jsType = JSResolveUtil.getExpressionJSType(expression);
      if (jsType instanceof JSCustomElementType && ((JSCustomElementType)jsType).getElement() instanceof JSPackage) {
        return null;
      }

      if (ActionScriptTypeUtils.isActionScriptVectorType(jsType)) {
        if (expression instanceof JSCallExpression) {
          expression = ((JSCallExpression)expression).getMethodExpression();
        }
        if (expression instanceof JSReferenceExpression) {
          PsiElement resolve = ((JSReferenceExpression)expression).resolve();
          if (resolve instanceof JSFunction && !((JSFunction)resolve).isConstructor()) {
            jsType = getReturnTypeInContext((JSFunction)resolve, expression);
          }
        }
      }
      return jsType;
    }

    return null;
  }

  /**
   * Returns the return type of the function.
   * A method of {@code Vector} gets the type argument from the qualifier of {@code place}.
   */
  public static @Nullable JSType getReturnTypeInContext(@NotNull JSFunctionItem function, @Nullable PsiElement place) {
    JSType returnType = JSFunctionImpl.evaluateReturnTypeFromHierarchy(function);
    String name;
    if (returnType instanceof JSAnyType && ("pop".equals(name = function.getName()) || "shift".equals(name))) {
      PsiElement element = findParent(function);
      JSType classType = element instanceof JSClass ? ((JSClass)element).getJSType() : null;
      if (classType != null && ActionScriptTypeUtils.isActionScriptVectorType(classType)) {
        if (place instanceof JSReferenceExpression) {
          JSExpression instance = ((JSReferenceExpression)place).getQualifier();
          if (instance != null) {
            String qualifiedExpressionType = getQualifiedExpressionType(instance, place.getContainingFile());
            if (qualifiedExpressionType != null) {
              JSResolveUtil.GenericSignature signature = JSResolveUtil.extractGenericSignature(qualifiedExpressionType);
              if (signature != null) {
                return JSTypeParser.createType(function.getProject(), signature.genericType, JSTypeSourceFactory.createTypeSource(place));
              }
            }
          }
        }
      }
    }
    else if (ActionScriptTypeUtils.isGenericActionScriptVectorType(returnType) && place instanceof JSExpression expression) {
      JSExpression processedExpression = expression;
      if (place instanceof JSReferenceExpression) {
        processedExpression = ((JSReferenceExpression)place).getQualifier();
      }

      if (processedExpression != null && processedExpression != expression) {
        JSExpression expressionToCheckType = processedExpression;
        PsiElement parent = processedExpression.getContext();
        if (parent instanceof JSCallExpression) expressionToCheckType = (JSExpression)parent;
        final String expressionType =
          getQualifiedExpressionType(expressionToCheckType, expression.getContainingFile());
        if (expressionType != null && (expressionType.equals(VECTOR_CLASS_NAME) || expressionType.startsWith(
          VECTOR_CLASS_NAME + ".<"))) {
          return JSTypeParser.createType(function.getProject(), expressionType, JSTypeSourceFactory.createTypeSource(place));
        }
      }
    }

    return returnType;
  }

  public static @Nullable JSType getTypeFromClass(@NotNull JSReferenceExpression expression, @NotNull JSClass resolveResult) {
    PsiElement parent = expression.getParent();
    if (parent instanceof JSExpression) parent = JSUtils.unparenthesize((JSExpression)parent);
    String psiElementType = parent instanceof JSReferenceExpression ||
                            isExprInStrictTypeContext(expression) ||
                            PsiTreeUtil.getChildOfType(expression, JSE4XNamespaceReference.class) != null ||
                            parent instanceof JSCallExpression ?
                            resolveResult.getQualifiedName() : "Class";
    JSTypeSource typeSource = JSTypeSourceFactory.createTypeSource(expression, false);
    if (psiElementType != null) {
      JSType namedType = JSNamedTypeFactory.createType(psiElementType, typeSource, JSContext.UNKNOWN);
      return ActionScriptTypeUtils.isActionScriptVectorType(namedType) ?
             JSTypeParser.createType(expression.getProject(), JSImportHandlingUtil.resolveTypeName(expression.getText(), expression),
                                     typeSource) :
             namedType;
    }
    return null;
  }

  private static boolean processTopPackages(JSResolveProcessorEx processor, ResolveState state, Project project, GlobalSearchScope scope) {
    if (processor instanceof ActionScriptResolveProcessor asProcessor && asProcessor.skipTopLevelItems()) return true;
    return JSPackageIndexSupport.getInstance().processElementsInScope(
      "", processor.getName(),
      (file, name, kind, isPublic) -> {
        if (kind != JSPackageIndexInfo.Kind.PACKAGE) return true;
        return processor.execute(new JSPackageWrapper(name, project, scope), state);
      },
      scope,
      project
    );
  }

  // A JavaScript processor can also visit the ActionScript PSI, and it has none of the ActionScript options.
  public static boolean needsAllVariants(@NotNull PsiScopeProcessor processor) {
    return processor instanceof ActionScriptResolveProcessor asProcessor && asProcessor.needsAllVariants();
  }

  public static boolean needPackages(@NotNull PsiScopeProcessor processor) {
    return processor instanceof ActionScriptResolveProcessor asProcessor && asProcessor.needPackages();
  }

  public static @Nullable String getQualifiedNameToImport(@NotNull PsiScopeProcessor processor) {
    return processor instanceof ActionScriptResolveProcessor asProcessor ? asProcessor.getQualifiedNameToImport() : null;
  }

  public static boolean shouldProcessTopLevelGlobalContext(@NotNull PsiElement place, @NotNull PsiScopeProcessor processor) {
    PsiElement placeParent;

    return shouldProcessImports(place, processor) &&
             (!((placeParent = place.getParent()) instanceof JSCallExpression) ||
                ( place instanceof JSReferenceExpression &&
                  ((JSReferenceExpression)place).getQualifier() != null &&
                  needsAllVariants(processor)
                ) ||
                placeParent instanceof JSNewExpression);
  }

  public static boolean shouldProcessImports(@NotNull PsiElement place, @NotNull PsiScopeProcessor processor) {
    if (!(processor instanceof JSResolveProcessorEx) || ((JSResolveProcessorEx)processor).isLocalResolve()) return false;
    return (!(place instanceof JSReferenceExpression) ||
           ((JSReferenceExpression)place).getQualifier() == null ||
           needsAllVariants(processor)
    );
  }

  public static boolean processGlobalActionScriptThings(@NotNull PsiScopeProcessor processor,
                                                        @NotNull ResolveState state,
                                                        @NotNull PsiElement place,
                                                        @NotNull PsiElement scope) {
    DialectOptionHolder holder = DialectDetector.dialectOfElement(scope);
    if (holder == null || !(processor instanceof JSResolveProcessorEx processorEx)) {
      return true;
    }

    if (holder.isECMA4 &&
        (shouldProcessImports(place, processor) ||
         (place.getParent() instanceof JSImportStatement &&
          processorEx.getName() == null))) {
      return processGlobalThings(processorEx, state, place, scope);
    }

    return true;
  }

  public static boolean processGlobalThings(JSResolveProcessorEx processor, ResolveState state, PsiElement place, PsiElement context) {
    boolean result = true;
    final Project project = context.getProject();
    final GlobalSearchScope scope = JSResolveUtil.getResolveScope(context);
    PsiElement placeParent = place.getParent();

    if (shouldProcessTopLevelGlobalContext(place, processor)) {
      // package can not be resolved
      if (!(place instanceof JSReferenceExpression) ||
          placeParent instanceof JSReferenceExpression ||
          placeParent instanceof JSNamedElement && ActionScriptFunctionImpl.getNamespaceReference((JSNamedElement)placeParent) == place ||
          needPackages(processor) ||
          processor.getName() == null ) {
        result = processTopPackages(processor, state, project, scope);
      }
    }

    if (result && !needPackages(processor)) {
      boolean refExpr = place instanceof JSReferenceExpression;
      GlobalSymbolsAcceptanceState acceptOnlyClasses = null;
      if(refExpr && isExprInTypeContext((JSReferenceExpression)place)) {
        acceptOnlyClasses = GlobalSymbolsAcceptanceState.ACCEPT_ONLY_CLASSES;
      }

      if (acceptOnlyClasses == GlobalSymbolsAcceptanceState.ACCEPT_ONLY_CLASSES &&
          processor.getName() == null &&
          isInsideArtificialAttrList((JSReferenceExpression)place)
        ) {
        acceptOnlyClasses = null;
      }

      if (acceptOnlyClasses == GlobalSymbolsAcceptanceState.ACCEPT_ONLY_CLASSES &&
          placeParent instanceof JSImportStatement &&
          processor.getName() == null
         ) {
        acceptOnlyClasses = null;
      }

      if (placeParent instanceof JSUseNamespaceDirective) {
        acceptOnlyClasses = GlobalSymbolsAcceptanceState.ACCEPT_NAMESPACE_DECLARATIONS;
      } else if ((placeParent instanceof JSAttributeList && ActionScriptResolveUtil.isPlaceWhereNsCanBe(placeParent)) ||
                 (placeParent instanceof JSExpressionStatement && ActionScriptResolveUtil.isPlaceWhereNsCanBe(placeParent))) {
        final PsiElement parent = findParent(placeParent);
        if (parent instanceof JSExpressionCodeFragment) {
          acceptOnlyClasses = GlobalSymbolsAcceptanceState.ACCEPT_ONLY_CLASSES;
        }
        else {
          acceptOnlyClasses = parent instanceof JSClass ?
                              GlobalSymbolsAcceptanceState.ACCEPT_NAMESPACE_DECLARATIONS : GlobalSymbolsAcceptanceState.ACCEPT_NO_CLASSES;
        }
      }

      result = processTopLevelClasses(processor, state, project, scope, acceptOnlyClasses, true);
    }
    return result;
  }

  public static boolean processTopLevelClasses(JSResolveProcessorEx processor, ResolveState state, Project project,
                                               final GlobalSearchScope scope, GlobalSymbolsAcceptanceState acceptOnlyClasses,
                                               boolean acceptQualifiedElements) {
    boolean result = true;
    final String resolvedName = processor.getName();
    ActionScriptResolveProcessor asProcessor = processor instanceof ActionScriptResolveProcessor p ? p : null;
    PsiElement resolvePlace = asProcessor != null ? asProcessor.getPlace() : null;

    if (resolvedName == null) {
      if (asProcessor != null && asProcessor.skipTopLevelItems()) return true;

      for(String s: StubIndexSupport.getInstance().getAllKeys(ActionScriptNameIndex.KEY, project)) {
        if (asProcessor != null && !asProcessor.needTopLevelClassName(s)) {
          continue;  // TODO skip this using JSPackageIndex
        }

        if (ARGUMENTS_TYPE_NAME.equals(s)) continue;
        for(JSQualifiedNamedElement e:StubIndexSupport.getInstance().getElements(ActionScriptNameIndex.KEY, s, project, scope, JSQualifiedNamedElement.class)) {

          if (e instanceof JSAttributeListOwner && hasExcludeClassMetadata((JSAttributeListOwner)e)) continue;

          if (!acceptableSymbol(e, acceptOnlyClasses, acceptQualifiedElements, resolvePlace)) continue;
          result &= processor.execute(e, state);
        }
      }
    }
    else {
      for(JSQualifiedNamedElement e: StubIndexSupport.getInstance().getElements(JSIndexKeys.JS_QUALIFIED_ELEMENT_INDEX_KEY, resolvedName, project, scope,
                                                                                JSQualifiedNamedElement.class)) {
        if (!StringUtil.equals(e.getName(), resolvedName)) continue;

        if (!acceptableSymbol(e, acceptOnlyClasses, acceptQualifiedElements, resolvePlace)) continue;
        result = processor.execute(e, state);
        if (!result) break;
      }
    }
    return result;
  }

  public static boolean acceptableSymbol(JSQualifiedNamedElement e, GlobalSymbolsAcceptanceState acceptOnlyClasses,
                                         boolean acceptQualifiedElements, PsiElement place) {
    if (acceptOnlyClasses == GlobalSymbolsAcceptanceState.ACCEPT_ONLY_CLASSES) {
      if (!(e instanceof JSClass)) return false;
    }
    else if (acceptOnlyClasses == GlobalSymbolsAcceptanceState.ACCEPT_NO_CLASSES) {
      if (e instanceof JSClass) return false;
    }
    else if (acceptOnlyClasses == GlobalSymbolsAcceptanceState.ACCEPT_NAMESPACE_DECLARATIONS) {
      if (!(e instanceof JSNamespaceDeclaration) && !(e instanceof JSVariable)) return false;
    }

    String qName = e.getQualifiedName();
    boolean isNotTopLevel = qName != null && qName.indexOf('.') != -1;

    if (!isNotTopLevel && !isAccessibleSymbol(e, place)) return false;

    if (!acceptQualifiedElements) {
      if (isNotTopLevel) return false;
    }

    if ((e instanceof JSVariable || e instanceof JSFunction) && !ActionScriptDialectDetector.isActionScript(e)) {
      return false;
    }

    return true;
  }

  public static boolean isAccessibleSymbol(JSQualifiedNamedElement subject, PsiElement context) {
    if (isFileLocalSymbol(subject)) {
      return context != null && isFileLocalSymbolAccessible(subject, context);
    }
    else {
      return true;
    }
  }

  private static boolean isFileLocalSymbolAccessible(PsiElement subject, PsiElement context) {
     PsiFile contextFile = context.getContainingFile().getOriginalFile();
     if (contextFile instanceof PsiCodeFragment) {
       PsiElement fragmentContext = JSResolveUtil.getContext(contextFile);
       if (fragmentContext != null) {
         contextFile = fragmentContext.getContainingFile();
       }
     }
     return subject.getContainingFile() == contextFile;
   }

  public static boolean isAccessibleFromCurrentActionScriptPackage(PsiElement element, String packageName2, PsiElement place) {
    if (place == null || element !=null && !ActionScriptDialectDetector.isActionScript(element)) {
      return true;
    }

    if (packageName2 == null) return false;

    final PsiFile containingFile = place.getContainingFile();

    if (place.getParent() instanceof JSReferenceListMember && containingFile instanceof JSFile &&
        XmlBackedJSClassImpl.isImplementsAttribute((JSFile)containingFile) &&
        element instanceof JSAttributeListOwner) {
      JSAttributeList attrList = ((JSAttributeListOwner)element).getAttributeList();
      if (attrList != null) {
        if (attrList.getAccessType() != JSAttributeList.AccessType.PUBLIC) {
          return false;
        }
      }
    }

    if (!isAccessibleFromActionScriptPackage(element, packageName2)) {
      return (getPackageName(element).isEmpty() || packageName2.isEmpty()) &&
             ((isFileLocalSymbol(element) && isFileLocalSymbolAccessible(element, place)) ||
              ActionScriptResolveProcessor.toSkipPackageLocalCheck(place));
    }
    return true;
  }

  public static boolean isAccessibleFromActionScriptPackage(@Nullable PsiElement element, @NotNull String forcedPackageName) {
    if (!(element instanceof JSAttributeListOwner) || !ActionScriptDialectDetector.isActionScript(element)) {
      return true;
    }

    JSAttributeList attributeList = ((JSAttributeListOwner)element).getAttributeList();

    if (attributeList != null) {
      JSAttributeList.AccessType accessType = attributeList.getAccessType();
      if (accessType == JSAttributeList.AccessType.PRIVATE &&
          element instanceof JSClass) {
        return false; // TODO we check here for classes since included members looks this way too
      }

      if ((accessType == JSAttributeList.AccessType.PACKAGE_LOCAL && ActionScriptPsiImplUtil.getNamespace(attributeList) == null) &&
          ( !(element instanceof JSFunction) ||     // no visibility specified constructor is accessible
            !((JSFunction)element).isConstructor()
          ) &&
          !isQualifiedAS2Symbol(element)
         ) {
        PsiElement parent = findParent(element);

        if (parent instanceof JSClass) {
          if (((JSClass)parent).isInterface()) return true;
        } else if (!(parent instanceof JSFile) && !(parent instanceof JSPackageStatement)) {
          return true;
        }

        String packageName2 = getPackageName(element);
        if (!forcedPackageName.equals(packageName2)) {
          return false;
        }

        if (forcedPackageName.isEmpty() &&
            element instanceof JSClass && // TODO we check here for classes since included members looks this way too
            isFileLocalSymbol(element)) {
          return false;
        }
      }
    }
    return true;
  }

  private static boolean isQualifiedAS2Symbol(PsiElement element) {
    String qName;
    if (element instanceof JSQualifiedNamedElement &&
        (qName = ((JSQualifiedNamedElement)element).getQualifiedName()) != null &&
        !StringUtil.getPackageName(qName).isEmpty() &&
        findParent(element) instanceof JSFile
       ) {
      return true;
    }
    return false;
  }

  public static boolean isAccessibleFromCurrentActionScriptPackage(PsiElement element, PsiElement place) {
    return isAccessibleFromCurrentActionScriptPackage(element, place != null ? getPackageNameFromPlace(place) : null, place);
  }

  public static boolean isActionScriptClassMemberExceptOverride(@NotNull JSPsiElementBase member) {
    if (ActionScriptDialectDetector.isActionScript(member) && findParent(member) instanceof JSClass) {
      final JSAttributeList attributeList = member instanceof JSAttributeListOwner ? ((JSAttributeListOwner)member).getAttributeList() : null;

      if (attributeList == null ||
          !attributeList.hasModifier(JSAttributeList.ModifierType.OVERRIDE) ||
          attributeList.hasModifier(JSAttributeList.ModifierType.STATIC) ||
          attributeList.getAccessType() == JSAttributeList.AccessType.PRIVATE) {
        return true;
      }
    }
    return false;
  }

  public static String buildQualifiedName(String packageName, String className) {
    return (packageName != null && !packageName.isEmpty() ? packageName + "." : "") + className;
  }

  public static @Nullable JSExpression getRealRefExprQualifier(final JSReferenceExpression expr) {
    if (!(expr instanceof JSReferenceExpressionImpl)) return null;

    JSExpression qualifier = expr.getQualifier();
    if (qualifier != null) return qualifier;

    if (isExprInTypeContext(expr) && ActionScriptDialectDetector.isActionScript(expr)) {
      final JSImportedElementResolveResult resolved = ActionScriptResolveUtil.resolveTypeNameUsingImports(expr);
      if (resolved == null) return expr.getQualifier();

      return getRealRefExprQualifierFromResult(expr, resolved);
    }

    return null;
  }

  public static @Nullable JSExpression getRealRefExprQualifierFromResult(final JSReferenceExpression expr, final JSImportedElementResolveResult resolved) {
    final JSResolveUtil.GenericSignature signature = JSResolveUtil.extractGenericSignature(resolved.qualifiedName);
    final String typeWithoutSignature = signature != null ? signature.elementType : resolved.qualifiedName;
    return JSPsiElementFactory.createJSExpression(typeWithoutSignature, expr, JSReferenceExpression.class).getQualifier();
  }

  /**
   * Returns the package of the class or of the package statement that contains the context.
   */
  public static @Nullable String findPackageStatementQualifier(@NotNull PsiElement context) {
    if (context instanceof JSClass jsClass) {
      String qName = jsClass.getQualifiedName();
      if (qName != null) {
        int i = qName.lastIndexOf('.');
        return i != -1 ? qName.substring(0, i) : null;
      }
    }
    JSPackageStatement packageStatement = PsiTreeUtil.getNonStrictParentOfType(context, JSPackageStatement.class);
    return packageStatement != null ? packageStatement.getQualifiedName() : null;
  }

  @SuppressWarnings("unchecked")
  private static final Class<? extends JSQualifiedNamedElement>[] PACKAGE_ELEMENTS =
    new Class[]{JSVariable.class, JSNamespaceDeclaration.class, JSPackageStatement.class, JSPackage.class, JSFunction.class,
      JSClass.class};

  /**
   * Returns the package of the ActionScript code at the place. For the code of an MXML file, returns the package of the file.
   * Returns null for an MXML file outside the source roots.
   */
  public static @Nullable String getPackageNameFromPlace(@NotNull PsiElement place) {
    JSQualifiedNamedElement namedElement = PsiTreeUtil.getContextOfType(place, false, PACKAGE_ELEMENTS);

    while (namedElement instanceof JSFunction || namedElement instanceof JSVariable || namedElement instanceof JSDefinitionExpression) {
      PsiElement namedElementParent = findParent(namedElement);
      if (namedElementParent instanceof JSQualifiedNamedElement qualifiedParent) {
        namedElement = qualifiedParent;
      }
      else {
        namedElement = PsiTreeUtil.getContextOfType(namedElementParent, true, JSQualifiedNamedElement.class);
      }
    }

    if (namedElement == null) {
      PsiFile containingFile = place.getContainingFile().getOriginalFile();
      PsiElement context = containingFile.getContext();
      if (context != null) containingFile = context.getContainingFile().getOriginalFile();
      if (FlexSupportLoader.isMxmlOrFxgFile(containingFile)) {
        return JSResolveUtil.getExpectedPackageNameFromFile(containingFile.getVirtualFile(), containingFile.getProject());
      }
    }
    String packageName = namedElement instanceof JSPackageStatement
                         ? namedElement.getQualifiedName()
                         : namedElement != null ? getPackageName(namedElement) : "";
    return packageName != null ? packageName : "";
  }

  /**
   * Returns the package of the ActionScript element, or the package of its class for a class member.
   */
  public static @NotNull String getPackageName(PsiElement element) {
    PsiElement parent = findParent(element);
    if (parent instanceof JSClass) return getPackageName(parent);
    DialectOptionHolder dialect = DialectDetector.dialectOfElement(element);
    if (dialect != DialectOptionHolder.ECMA_4 && (dialect == null || !dialect.isTypeScript)) return "";

    JSQualifiedName namespace = ((JSQualifiedNamedElement)element).getNamespace();
    return namespace != null ? namespace.getQualifiedName() : "";
  }

  /**
   * Consider using a more specialized method.
   */
  @StubSafe
  public static @Nullable PsiElement findParent(final @NotNull PsiElement element) {
    PsiElement parent = element.getContext();
    if (element instanceof JSVariable) {
      if (parent != null) parent = parent.getContext();
    }
    if (parent instanceof JSBlockStatement) {
      PsiElement grandParent = parent.getParent(); // JSBlockStatement is non-stub anyway

      if (parent instanceof ActionScriptConditionalCompileBlock) {
        parent = grandParent;
      }
      else if (grandParent instanceof JSClass) {
        parent = grandParent; // static initializer block
      }
      else if (grandParent instanceof JSFile) {
        JSClass xmlBackedClass = ActionScriptResolveUtil.getXmlBackedClass((JSFile)grandParent);
        if (xmlBackedClass != null) {
          return xmlBackedClass; // static initializer block in MXML class
        }
      }
    }
    return parent instanceof JSFile ? findParentClass((JSFile)parent) : parent;
  }


  /**
   * The ActionScript variant of {@link JSResolveUtil#findParentClass}. It also finds the class of an MXML file.
   */
  public static PsiElement findParentClass(final @NotNull JSFile file) {
    JSClass xmlBackedClass = getXmlBackedClass(file);
    if (xmlBackedClass != null) {
      return xmlBackedClass;
    }

    PsiElement forcedContext = JSResolveUtil.getContext(file);
    if (forcedContext instanceof JSClass) {
      return forcedContext;
    }

    if (forcedContext instanceof JSFile jsFile) {
      return findParentClass(jsFile);
    }

    if (forcedContext instanceof PsiFile psiFile && FlexSupportLoader.isFlexMxmFile(psiFile)) {
      return XmlBackedJSClassFactory.getXmlBackedClass((XmlFile)forcedContext);
    }

    if (forcedContext instanceof XmlElement) {
      PsiFile containingFile = forcedContext.getContainingFile();
      if (FlexSupportLoader.isFlexMxmFile(containingFile)) {
        return XmlBackedJSClassFactory.getXmlBackedClass((XmlFile)containingFile);
      }
    }

    if (forcedContext != null) {
      JSClass jsClass = PsiTreeUtil.getParentOfType(forcedContext, JSClass.class);
      if (jsClass != null) return jsClass;
      PsiFile containingFile = forcedContext.getContainingFile();
      if (containingFile instanceof JSFile jsFile && containingFile != file) {
        return findParentClass(jsFile);
      }
    }
    return file;
  }

  /**
   * The ActionScript variant of {@link JSResolveUtil#getClassOfContext(PsiElement)}. It also finds the class of an MXML file.
   */
  @Contract("null -> null")
  public static @Nullable JSClass getClassOfContext(@Nullable PsiElement node) {
    return getClassOfContext(node, false);
  }

  public static @Nullable JSClass getClassOfContext(@Nullable PsiElement node, boolean strict) {
    if (node == null) return null;
    if (strict) {
      JSFunction fun = JSPsiImplUtils.getParentFunctionThroughLambdas(node);
      if (fun != null) {
        PsiElement parent = findParent(fun);
        return parent instanceof JSClass ? (JSClass)parent : null;
      }
    }

    final JSClass jsClass = PsiTreeUtil.getContextOfType(node, JSClass.class);
    if (jsClass != null) {
      return jsClass;
    }
    final PsiElement context = getClassReferenceForXmlFromContext(node.getContainingFile());
    return context instanceof JSClass ? (JSClass)context : null;
  }

  /**
   * The ActionScript variant of {@link JSInheritanceUtil#isParentClass(JSClass, JSClass, boolean, GlobalSearchScope)}.
   * It resolves the super classes in the given scope.
   */
  public static boolean isParentClass(final @NotNull JSClass clazz,
                                      final @NotNull JSClass parentClass,
                                      boolean strict,
                                      final @NotNull GlobalSearchScope resolveScope) {
    if (!strict && clazz.isEquivalentTo(parentClass)) return true;
    if (JSInheritanceUtil.getEnforcedScope() != null) {
      return JSInheritanceUtil.isParentClass(clazz, parentClass, strict, resolveScope);
    }
    return JSInheritanceUtil.withEnforcedScope(() -> JSInheritanceUtil.isParentClass(clazz, parentClass, strict, resolveScope),
                                               resolveScope);
  }

  public static boolean isParentClass(final @NotNull JSClass clazz,
                                      final @NotNull JSClass parentClass,
                                      boolean strict,
                                      @Nullable PsiElement context) {
    return isParentClass(clazz, parentClass, strict, JSResolveUtil.getResolveScope(context != null ? context : clazz));
  }

  public static boolean isParentClass(final @NotNull JSClass clazz, final @NotNull JSClass parentClass, boolean strict) {
    return isParentClass(clazz, parentClass, strict, JSResolveUtil.getResolveScope(clazz));
  }

  public static boolean isParentClass(@NotNull JSClass clazz, @NotNull JSClass parentClass) {
    return isParentClass(clazz, parentClass, true);
  }

  public enum GlobalSymbolsAcceptanceState {
    ACCEPT_ONLY_CLASSES, ACCEPT_NO_CLASSES, ACCEPT_NAMESPACE_DECLARATIONS, WHATEVER
  }

  public interface MetaDataProcessor {
    boolean process(final @NotNull JSAttribute jsAttribute);

    boolean handleOtherElement(final PsiElement el, PsiElement context, @Nullable Ref<PsiElement> continuePassElement);
  }

  // TODO remove this method, call generic one processing includes as well (like findParent())
  public static PsiElement getClassReferenceForXmlFromContext(PsiElement parent) {
    final PsiElement context = parent != null ? parent.getContext():null;
    if (context instanceof XmlElement && context.getContainingFile() instanceof XmlFile) {
      return XmlBackedJSClassImpl.getContainingComponent((XmlElement)context);
    }
    return parent;
  }

  public static @Nullable XmlBackedJSClass getXmlBackedClass(final @NotNull JSFile injectedJsFile) {
    final PsiElement context = injectedJsFile.getContext();
    if (context instanceof XmlAttributeValue || context instanceof XmlText) {
      return XmlBackedJSClassImpl.getContainingComponent((XmlElement)context);
    }
    return null;
  }

  /**
   * The ActionScript variant of {@link JSUtils#getMemberContainingClass}. It also finds the MXML class of a member in an injected file.
   */
  public static @Nullable JSClass getMemberContainingClass(@Nullable PsiElement member) {
    JSClass jsClass = JSUtils.getMemberContainingClass(member);
    if (jsClass != null || member == null) return jsClass;

    PsiElement context = member instanceof JSVariable ? member.getContext() : member;
    PsiElement file = context == null ? null : context.getContext();
    if (member instanceof JSFunction || member instanceof JSVariable) {
      return file instanceof JSFile jsFile ? getXmlBackedClass(jsFile) : null;
    }
    return null;
  }

  /**
   * The ActionScript variant of {@link JSResolveUtil#iterateOverrides}.
   * It finds the MXML class of a member in an injected file, and it takes the namespace of the member into account.
   */
  public static boolean iterateOverrides(@NotNull JSPsiElementBase node, @NotNull JSOverrideHandler handler, boolean onlyFunctions) {
    JSClass parentClass = getMemberContainingClass(node);
    if (parentClass == null) return true;
    if (node instanceof JSFunction function && function.isConstructor()) return true;

    final String name = node.getName();
    if (name == null) return true;

    String namespace = node instanceof JSAttributeListOwner attributeListOwner
                       ? ActionScriptPsiImplUtil.getNamespaceValue(attributeListOwner.getAttributeList())
                       : null;
    final ActionScriptSuperMemberResolveProcessor resolveProcessor =
      new ActionScriptSuperMemberResolveProcessor(name, node, onlyFunctions, namespace);

    for (JSClass superClass : parentClass.getSuperClasses()) {
      if (superClass == parentClass) break;
      superClass.processDeclarations(resolveProcessor, ResolveState.initial(), superClass, node);

      List<PsiElement> elements = resolveProcessor.getResults();
      PsiElement element = ContainerUtil.getFirstItem(elements);
      if (element == null) continue;
      JSClass resultMemberContainingClass = getMemberContainingClass(element);

      if (resultMemberContainingClass != null) {
        List<JSPsiElementBase> results = ContainerUtil.mapNotNull(elements, el -> ObjectUtils.tryCast(el, JSPsiElementBase.class));
        if (!handler.process(results, superClass, resultMemberContainingClass.getQualifiedName())) {
          return false;
        }
      }
    }
    return true;
  }


  public static @Nullable Pair<? extends PsiElement, String> getElementThatShouldBeQualified(final PsiElement element, String fqn) {
    final JSReferenceExpression reference = PsiTreeUtil.getNonStrictParentOfType(element, JSReferenceExpression.class);
    if (reference != null) {
      PsiElement parent = reference.getParent();
      if (parent instanceof JSImportStatement ||
          (parent instanceof JSReferenceListMember && reference.getContainingFile().getContext() != null)) {
        return Pair.create(reference, fqn);
      }
    }

    if (element.getContainingFile() instanceof JSExpressionCodeFragment) { // don't try to import in text fields
      return Pair.create(reference, fqn);
    }
    return null;
  }


  public abstract static class JSInjectedFilesVisitor implements PsiLanguageInjectionHost.InjectedPsiVisitor, XmlBackedJSClass.InjectedFileVisitor {
    @Override
    public void visit(final @NotNull PsiFile injectedPsi, final @NotNull List<? extends PsiLanguageInjectionHost.Shred> places) {
      if (injectedPsi instanceof JSFile) {
        process((JSFile)injectedPsi);
      }
    }

    protected abstract void process(JSFile file);

    @Override
    public void visit(XmlTag rootTag, JSFile file) {
      process(file);
    }
  }


  public static boolean processAllGlobalsInXmlFile(final PsiScopeProcessor processor, final XmlFile xmlFile, final PsiElement place) {
    JSClass clazz = XmlBackedJSClassFactory.getXmlBackedClass(xmlFile);
    if (clazz != null && !clazz.processDeclarations(processor, ResolveState.initial(), clazz, place)) return false;
    return true;
  }

  /**
   * The ActionScript variant of {@link JSResolveUtil#findParameterForUsedArgument}.
   * For a binding in an MXML attribute value, it also finds the parameter of the set accessor of the attribute.
   */
  public static @Nullable JSParameterItem findParameterForUsedArgument(@NotNull JSExpression mainOccurrence,
                                                                       @NotNull JSArgumentList parent) {
    JSParameterItem parameter = JSResolveUtil.findParameterForUsedArgument(mainOccurrence, parent);
    if (parameter != null) return parameter;

    PsiElement firstChild = parent.getFirstChild();
    if (firstChild == null) return null;
    PsiElement originalFirstChild = PsiUtilCore.getOriginalElement(firstChild, firstChild.getClass());
    JSCallExpression originalCall = PsiTreeUtil.getParentOfType(originalFirstChild, JSCallExpression.class);
    if (originalCall == null) return null;

    PsiElement context;
    if (originalCall.getMethodExpression() instanceof JSParenthesizedExpression methodExpr &&
        (context = methodExpr.getContainingFile().getContext()) instanceof XmlAttributeValue &&
        context.getParent() instanceof XmlAttribute attribute &&
        attribute.getDescriptor() instanceof AnnotationBackedDescriptor descriptor &&
        descriptor.getDeclaration() instanceof JSFunction setter) {
      return JSResolveUtil.getParameterFromSetAccessor(setter);
    }
    return null;
  }


  public static boolean isPlaceWhereNsCanBe(final PsiElement parent) {
    final PsiElement grandParent = parent.getParent();
    return grandParent instanceof JSClass || grandParent instanceof JSPackageStatement || (grandParent instanceof JSFile && grandParent.getContext() == null);
  }

  public static JSClass getClassFromTagNameInMxml(final PsiElement psiElement) {
    XmlTag tag = psiElement != null ? PsiTreeUtil.getNonStrictParentOfType(psiElement, XmlTag.class):null;
    if (tag != null && (!tag.getNamespacePrefix().isEmpty() || FlexSupportLoader.isFlexMxmFile(tag.getContainingFile()))) {
      if (XmlBackedJSClassImpl.SCRIPT_TAG_NAME.equals(tag.getLocalName())) {
        tag = ((XmlFile)tag.getContainingFile()).getDocument().getRootTag();
      }
      final XmlElementDescriptor descriptor = tag.getDescriptor();

      if (descriptor != null) {
        PsiElement decl = descriptor.getDeclaration();
        if (decl instanceof JSClass) return ((JSClass)decl);
        else if (decl instanceof XmlFile) {
          return XmlBackedJSClassFactory.getXmlBackedClass((XmlFile)decl);
        }
      }
    }
    return null;
  }

  // for TS and JS always returns null because for ts interface element can be extended by another same named interface
  public static PsiElement findClassFromNamespace(final @NotNull String qname, final @NotNull PsiElement context) {
    return ActionScriptPsiExtensions.getInstance().findClassFromNamespace(qname, context);
  }

  public static @Nullable JSImportedElementResolveResult resolveTypeNameUsingImports(final @NotNull JSReferenceExpression expr) {
    final JSImportHandler importHandler = JSDialectSpecificHandlersFactory.forElement(expr).getImportHandler();
    return importHandler instanceof ActionScriptImportHandler asImportHandler ? asImportHandler.resolveTypeNameUsingImports(expr) : null;
  }

  public static @Nullable JSImportStatement getActionScriptImport(@NotNull JSResolveResult result) {
    JSElement element = result.getImportElement();
    return element instanceof JSImportStatement ? (JSImportStatement)element : null;
  }

  public static boolean isActionScript(@NotNull ResultSink sink) {
    return sink.place != null && ActionScriptDialectDetector.isActionScript(sink.place);
  }

  public static void doProcessLocalDeclarations(@NotNull PsiElement context,
                                                @Nullable JSExpression qualifier,
                                                @NotNull JSResolveProcessorEx processor,
                                                boolean ecma,
                                                boolean completion,
                                                Boolean forceInTypeContext) {
    doProcessLocalDeclarations(context, qualifier, processor, ecma, completion, forceInTypeContext, null);
  }

  public static void doProcessLocalDeclarations(@NotNull PsiElement context,
                                                @Nullable JSExpression qualifier,
                                                @NotNull JSResolveProcessorEx processor,
                                                boolean ecma,
                                                boolean completion,
                                                Boolean forceInTypeContext,
                                                PsiElement forceStopElement) {
    JSClass jsClass = getClassOfContext(context, qualifier instanceof JSThisExpression);
    if (qualifier instanceof JSThisExpression && ES6PsiUtil.isInsideDecorator(qualifier)) {
      jsClass = getClassOfContext(jsClass, true); // todo consider ClassHeritage, are there edge cases there?
    }

    final boolean inTypeContext = JSReferenceExpressionImpl.isTypeContext(context, forceInTypeContext) ||
                                  forceInTypeContext == null &&
                                  context instanceof JSReferenceExpression reference && isExprInTypeContext(reference);
    final boolean whereTypeCanBe = inTypeContext ||
                                   qualifier == null && DialectDetector.isTypeScript(context) ||
                                   completion && ecma && isInPlaceWhereTypeCanBeDuringCompletion(context);
    PsiElement elToProcess = context;
    PsiElement scopeToStopAt = null;

    final PsiElement parent = context.getParent();
    boolean strictClassOffset = JSResolveUtil.getTopReferenceParent(parent) instanceof JSImportStatement;
    boolean toProcessMembers = !strictClassOffset;
    boolean toProcessHierarchy = qualifier != null || !inTypeContext || parent instanceof JSNewExpression;

    if (qualifier != null) {
      elToProcess = jsClass;

      if (jsClass == null) {
        if (qualifier instanceof JSThisExpression) {
          if (ecma) {
            final JSFunction nearestFunction = PsiTreeUtil.getParentOfType(context, JSFunction.class);
            elToProcess = nearestFunction != null && !(nearestFunction instanceof JSFunctionExpression) ? nearestFunction:context;
          } else {
            elToProcess = PsiTreeUtil.getParentOfType(context, JSProperty.class);
            if (elToProcess != null) scopeToStopAt = elToProcess.getParent();
          }
        } else if (qualifier instanceof JSSuperExpression) {
          elToProcess = getClassFromTagNameInMxml(context);
        }
      }
    }
    else if (ecma && whereTypeCanBe) {
      if (inTypeContext) {
        if (parent instanceof JSAttributeList &&
            JSResolveUtil.findParent(parent.getParent()) instanceof JSBlockStatement
           ) {
          toProcessHierarchy = true;
        }

        if (!(parent instanceof JSNewExpression) &&
            !(parent instanceof JSAttributeList) &&
            !(parent instanceof JSBinaryExpression) &&
            !(parent instanceof JSUseNamespaceDirective)
            ) {
          toProcessMembers = false;
          // get function since it can have imports
          final JSFunction nearestFunction = PsiTreeUtil.getParentOfType(context, JSFunction.class);
          elToProcess = nearestFunction != null ? nearestFunction.getFirstChild():jsClass;
        }

        if (completion) {
          addImplicitActionScriptTypes(context, processor, parent);
        }
      } else if (parent instanceof JSExpressionStatement && isPlaceWhereNsCanBe(parent)) {
        toProcessMembers = false;
        elToProcess = null;
      }
    }

    if (qualifier instanceof JSThisExpression || qualifier instanceof JSSuperExpression) {
      if (jsClass != null) {
        scopeToStopAt = jsClass;
        if (ecma) {
          JSFunctionExpression expression = PsiTreeUtil.getParentOfType(context, JSFunctionExpression.class);
          if (expression != null) {
            elToProcess = expression.getFirstChild();
          }
        }
      }
    }

    if (jsClass != null && (DialectDetector.isTypeScript(context) || DialectDetector.isES6(context))) {
      toProcessMembers = toProcessHierarchy = qualifier instanceof JSThisExpression || qualifier instanceof JSSuperExpression ||
                                              jsClass instanceof TypeScriptEnum;
      boolean contextSensitive = (qualifier instanceof JSThisExpression || qualifier instanceof JSSuperExpression || qualifier == null);
      if (contextSensitive) {
        processor.setProcessStatics(JSResolveUtil.calculateStaticFromContext(context));
      }
    }

    if (ecma && elToProcess == null && whereTypeCanBe) {
      elToProcess = PsiTreeUtil.getParentOfType(context, JSPackageStatement.class, JSFile.class);
      if (elToProcess != null) {
        elToProcess = PsiTreeUtil.getChildOfType(elToProcess, PsiWhiteSpace.class);  // this is hack, get rid of it
        if (elToProcess == null) elToProcess = context;
      }
    }

    processor.setTypeContext(whereTypeCanBe || (qualifier == null && parent instanceof JSReferenceExpression) || strictClassOffset);
    processor.setToProcessMembers(toProcessMembers);

    if (elToProcess != null) {
      processor.setToProcessHierarchy(toProcessHierarchy);
      processor.setToSkipClassDeclarationsOnce(qualifier instanceof JSSuperExpression);
      if (ecma) processor.setProcessStatics(isStaticContext(elToProcess));
      boolean wasWalkingUpTree = processor.setWalkingUpTree(true);
      ActionScriptTreeWalkUp.treeWalkUp(processor, elToProcess, elToProcess, context, forceStopElement == null ? scopeToStopAt : forceStopElement);

      processor.setWalkingUpTree(wasWalkingUpTree);
      processor.setToProcessHierarchy(false);
      processor.setToSkipClassDeclarationsOnce(false);
      processor.setProcessStatics(false);
    }
  }

  private static void addImplicitActionScriptTypes(@NotNull PsiElement context,
                                                   @NotNull JSResolveProcessorEx processor,
                                                   @Nullable PsiElement parent) {
    if (parent instanceof JSVariable ||
        parent instanceof JSFunction ||
        parent instanceof JSExpressionCodeFragment && ((JSExpressionCodeFragment)parent).isTypeContext()) {
      PsiFile containingFile = context.getContainingFile();
      PsiElement element = new JSImplicitElementImpl("*", null, containingFile);
      processor.execute(element, ResolveState.initial());

      if (parent instanceof JSFunction ||
          (parent instanceof JSExpressionCodeFragment && ((JSExpressionCodeFragment)parent).isTypeContext())) {
        element = new JSImplicitElementImpl("void", null, containingFile);
        processor.execute(element, ResolveState.initial());
      }
    }
  }

  private static boolean isStaticContext(PsiElement element) {
    JSElement parent =
      PsiTreeUtil.getParentOfType(element, JSVariable.class, JSFunction.class, JSClass.class, JSFile.class);
    if (parent instanceof JSClass) {
      return true;
    }
    if (parent instanceof JSFile) {
      PsiElement context = parent.getContext();
      if (context instanceof XmlText) {
        context = context.getParent();
      }
      if (context instanceof XmlTag && XmlBackedJSClassImpl.SCRIPT_TAG_NAME.equals(((XmlTag)context).getLocalName())) {
        return true;
      }
    }

    if (parent instanceof JSFunction) {
      PsiElement p = PsiTreeUtil.getParentOfType(element, JSFunction.class, JSAttributeList.class);
      if (p == ((JSFunction)parent).getAttributeList()) {
        // it's just a bare reference before some method in the class
        return true;
      }
    }
    return false;
  }

  /**
   * Unlike the JavaScript method, returns true for a reference in a generic signature or in an import statement.
   */
  public static boolean isExprInStrictTypeContext(@NotNull JSReferenceExpression expression) {
    PsiElement parent = expression.getParent();
    return parent instanceof JSGenericSignature ||
           parent instanceof JSImportStatement ||
           JSResolveUtil.isExprInStrictTypeContext(expression);
  }

  /**
   * Unlike the JavaScript method, returns true for a reference in a generic signature or in an import statement.
   */
  public static boolean isExprInTypeContext(@NotNull JSReferenceExpression expression) {
    return isExprInStrictTypeContext(expression) || JSResolveUtil.isExprInTypeContext(expression);
  }

  /**
   * Returns the classes of an {@code extends} or an {@code implements} list, also the class that owns the list.
   * {@link JSReferenceList#getReferencedClasses()} does not find an ActionScript class.
   */
  public static @NotNull List<JSClass> getReferencedClasses(@NotNull JSReferenceList referenceList) {
    List<JSClass> result = new ArrayList<>();
    for (String text : referenceList.getReferenceTexts()) {
      ContainerUtil.addIfNotNull(result, getReferencedClass(referenceList, text));
    }
    return result;
  }

  public static @Nullable JSClass getReferencedClass(@NotNull JSReferenceList referenceList, @Nullable String referenceText) {
    if (StringUtil.isEmpty(referenceText)) return null;
    JSImportHandler importHandler = JSDialectSpecificHandlersFactory.forElement(referenceList).getImportHandler();
    String qName = importHandler.resolveTypeName(referenceText, referenceList).getQualifiedName();
    return findClassFromNamespace(qName, referenceList) instanceof JSClass jsClass ? jsClass : null;
  }

  public static @Nullable PsiElement getArrayInitializingType(@NotNull JSNewExpression newExpression) {
    ASTNode node = newExpression.getNode().findChildByType(ActionScriptElementTypes.GENERIC_SIGNATURE);
    if (node == null) return null;

    final ASTNode identifierNode = node.findChildByType(JSVariableBaseImpl.IDENTIFIER_TOKENS_SET); // new <Object>[]
    if (identifierNode != null) return identifierNode.getPsi();

    final ASTNode starNode = node.findChildByType(JSTokenTypes.ANY_IDENTIFIER); // new <*>[]
    return starNode == null ? null : starNode.getPsi();
  }

  public static boolean isInPlaceWhereTypeCanBeDuringCompletion(PsiElement expr) {
    final PsiElement parent = expr.getParent();
    if (parent instanceof JSArgumentList || (parent instanceof JSVariable && ((JSVariable)parent).getInitializer() == expr)) {
      if (expr instanceof JSReferenceExpression) {
        JSExpression qualifier = ((JSReferenceExpression)expr).getQualifier();
        return qualifier == null || qualifier instanceof JSReferenceExpression;
      }
      return true;
    }
    if( parent instanceof JSExpressionStatement ) {
      if (expr instanceof JSReferenceExpression) {
        return ((JSReferenceExpression)expr).getQualifier() == null;
      }

      return true;
    }
    return false;
  }

  public static boolean isInsideArtificialAttrList(JSReferenceExpression place) {
    if(place.getParent() instanceof JSAttributeList) {
      // <complete>\n
      // var x;
      PsiElement next = PsiTreeUtil.nextLeaf(place);
      if (next instanceof PsiErrorElement) next = PsiTreeUtil.nextLeaf(next);
      return next instanceof PsiWhiteSpace && next.textContains('\n');
    }
    return false;
  }

  public static boolean shortReferenceIsAmbiguousOrUnequal(@NotNull String shortName,
                                                           PsiElement context,
                                                           String expectedFqn,
                                                           Boolean forceInTypeContext) {
    final ResolveResult[] results = resolveUnqualified(shortName, context, forceInTypeContext);
    if (results.length > 1) return true;
    if (results.length == 0) return false;

    PsiElement element = results[0].getElement();
    if (context.getParent() instanceof JSNewExpression && element instanceof JSFunction && element.getParent() instanceof JSClass) {
      element = element.getParent();
    }

    return element instanceof JSQualifiedNamedElement && !expectedFqn.equals(((JSQualifiedNamedElement)element).getQualifiedName());
  }

  private static boolean hasMultipleOccurenceDelimiters(String expectedType) {
    final String commentDelimiters = JSType.COMMENT_DELIMITERS;

    for(int i = 0; i < commentDelimiters.length(); ++i) {
      if(expectedType.indexOf(commentDelimiters.charAt(i)) != -1) {
        return true;
      }
    }
    return false;
  }

  public static ResolveResult @NotNull [] resolveUnqualified(@NotNull String referenceName,
                                                             @NotNull PsiElement context,
                                                             @Nullable Boolean forceInTypeContext) {
    // the incomplete sink keeps all declarations with the same short name, and the default sink merges some of them
    ResolveResultSink sink = new ResolveResultSink(context, referenceName, false, true);
    ActionScriptSinkResolveProcessor<?> resolveProcessor =
      new ActionScriptSinkResolveProcessor<>(referenceName, context, sink) {
        @Override
        public boolean execute(@NotNull PsiElement element, @NotNull ResolveState state) {
          if (!(element instanceof JSQualifiedNamedElement)) return true;
          super.execute(element, state);
          return true;
        }
      };
    resolveProcessor.setNeedsAllVariants();
    resolveProcessor.setForceImportsForPlace(!(context instanceof JSReferenceExpressionImpl));
    doProcessLocalDeclarations(context, null, resolveProcessor, true, false, forceInTypeContext);
    return uniqueResultsByQualifiedName(resolveProcessor.getResultsAsResolveResults());
  }

  private static ResolveResult @NotNull [] uniqueResultsByQualifiedName(ResolveResult @NotNull [] results) {
    Map<String, ResolveResult> uniqueResults = new HashMap<>();
    for (ResolveResult result : results) {
      final String qname = ((JSQualifiedNamedElement)result.getElement()).getQualifiedName();
      final ResolveResult existing = uniqueResults.get(qname);
      if (existing == null) {
        uniqueResults.put(qname, result);
      }
    }
    return !uniqueResults.isEmpty() ?
           uniqueResults.values().toArray(ResolveResult.EMPTY_ARRAY) :
           ResolveResult.EMPTY_ARRAY;
  }

  private static @Nullable String stripTypeDecorations(@Nullable String textFragment) {
    if (textFragment == null) return null;

    textFragment = textFragment.trim();
    // Google closure (http://code.google.com/closure/compiler/docs/js-for-compiler.html#types), ...VarArgType
    textFragment = StringUtil.trimStart(textFragment, "...");
    // Google closure, not null type !Type
    textFragment = StringUtil.trimStart(textFragment, "!");

    int i = textFragment.indexOf('?'); // Google closure: nullable type ?Type , old jsdoc Type?
    if (i != -1) {
      if (i == 0) {
        textFragment = textFragment.substring(1);
      }
      else {
        textFragment = textFragment.substring(0, i);
      }
    }
    if (i < 1) { // Google closure, optional parameter: Type=
      i = textFragment.indexOf('=');
      if (i != -1) textFragment = textFragment.substring(0, i);
    }

    textFragment = StringUtil.trimEnd(textFragment, ".");

    if (textFragment.startsWith("(") && textFragment.endsWith(")")) {
      textFragment = textFragment.substring(1, textFragment.length() - 1);
    }

    int commaIndex = textFragment.indexOf(',');
    if (commaIndex != -1 && textFragment.indexOf('{') == -1) {
      textFragment = textFragment.substring(0, commaIndex).trim(); // Dojo: Integer, optional
    }

    return textFragment;
  }

  public static @Nullable PsiElement getScopeInOriginalTree(@NotNull PsiElement scope) {
    if (scope instanceof ImplicitJSVariableImpl) return scope;
    PsiElement originalElement = CompletionUtilCoreImpl.getOriginalElement(scope);
    if (originalElement != null) return originalElement;
    PsiElement someElementAtOriginalTree = scope.getContainingFile().getOriginalFile().findElementAt(scope.getTextRange().getStartOffset());
    return someElementAtOriginalTree;
  }
}
