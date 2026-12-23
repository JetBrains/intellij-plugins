package com.intellij.lang.actionscript.psi;

import com.intellij.lang.ASTNode;
import com.intellij.lang.actionscript.ActionScriptTokenSets;
import com.intellij.lang.javascript.JSElementTypes;
import com.intellij.lang.javascript.JSTokenTypes;
import com.intellij.lang.javascript.ProjectFileIndexSupport;
import com.intellij.lang.javascript.StubIndexSupport;
import com.intellij.lang.javascript.documentation.JSDocumentationUtils;
import com.intellij.lang.javascript.flex.ActionScriptDialectDetector;
import com.intellij.lang.javascript.flex.FlexSupportLoader;
import com.intellij.lang.javascript.index.JSIndexKeys;
import com.intellij.lang.javascript.index.JSSymbolUtil;
import com.intellij.lang.javascript.psi.JSElement;
import com.intellij.lang.javascript.psi.JSEmbeddedContent;
import com.intellij.lang.javascript.psi.JSExecutionScope;
import com.intellij.lang.javascript.psi.JSFile;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSNamedElement;
import com.intellij.lang.javascript.psi.JSNamespace;
import com.intellij.lang.javascript.psi.JSQualifiedName;
import com.intellij.lang.javascript.psi.JSQualifiedNameImpl;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.JSSourceElement;
import com.intellij.lang.javascript.psi.JSType;
import com.intellij.lang.javascript.psi.JSVarStatement;
import com.intellij.lang.javascript.psi.JSVariable;
import com.intellij.lang.javascript.psi.StubUnsafe;
import com.intellij.lang.javascript.psi.e4x.JSE4XNamespaceReference;
import com.intellij.lang.javascript.psi.ecma6.TypeScriptModule;
import com.intellij.lang.javascript.psi.ecmal4.JSAttribute;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeListOwner;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeNameValuePair;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSConditionalCompileVariableReference;
import com.intellij.lang.javascript.psi.ecmal4.JSNamespaceDeclaration;
import com.intellij.lang.javascript.psi.ecmal4.JSPackageStatement;
import com.intellij.lang.javascript.psi.ecmal4.JSQualifiedNamedElement;
import com.intellij.lang.javascript.psi.ecmal4.XmlBackedJSClassFactory;
import com.intellij.lang.javascript.psi.ecmal4.impl.ActionScriptAttributeListImpl;
import com.intellij.lang.javascript.psi.impl.JSCachingNamespaceOwner;
import com.intellij.lang.javascript.psi.impl.JSPsiImplUtils;
import com.intellij.lang.javascript.psi.impl.JSUseScopeProvider;
import com.intellij.lang.javascript.psi.jsdoc.JSDocComment;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.lang.javascript.psi.types.JSArrayType;
import com.intellij.lang.javascript.psi.types.JSArrayTypeImpl;
import com.intellij.lang.javascript.psi.types.JSNamedTypeFactory;
import com.intellij.lang.javascript.psi.types.JSTypeParser;
import com.intellij.lang.javascript.psi.types.JSTypeSource;
import com.intellij.lang.javascript.psi.types.JSTypeSourceFactory;
import com.intellij.lang.javascript.psi.util.JSStubBasedPsiTreeUtil;
import com.intellij.openapi.project.DumbService;
import com.intellij.openapi.roots.LibraryOrSdkOrderEntry;
import com.intellij.openapi.roots.OrderEntry;
import com.intellij.openapi.roots.OrderRootType;
import com.intellij.openapi.roots.ProjectFileIndex;
import com.intellij.openapi.util.Comparing;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiComment;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.impl.source.PsiFileImpl;
import com.intellij.psi.search.GlobalSearchScope;
import com.intellij.psi.tree.TokenSet;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.psi.util.PsiUtilCore;
import com.intellij.psi.xml.XmlFile;
import com.intellij.util.Consumer;
import com.intellij.util.IncorrectOperationException;
import it.unimi.dsi.fastutil.Hash;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.util.Collection;
import java.util.Iterator;
import java.util.Objects;

/**
 * See com.intellij.javascript.flex.resolve.ActionScriptFlexPsiImplUtil
 */
public final class ActionScriptPsiImplUtil {

  /**
   * ActionScript variant of {@link JSPsiImplUtils#getNamespaceParent(JSNamedElement)}: a package gives the namespace, an AS class does not.
   */
  public static @Nullable JSQualifiedNamedElement getNamespaceParent(@NotNull JSNamedElement element) {
    PsiElement responsibleParent = element.getParent();

    if (responsibleParent instanceof JSVarStatement) {
      responsibleParent = responsibleParent.getParent();
    }

    if (responsibleParent instanceof JSPackageStatement ||
        responsibleParent instanceof TypeScriptModule ||
        (responsibleParent instanceof JSClass && !ActionScriptDialectDetector.isActionScript(responsibleParent))) {
      return (JSQualifiedNamedElement)responsibleParent;
    }
    return null;
  }

  public static @Nullable JSNamespace getNamespaceFromParent(@NotNull JSNamedElement element) {
    JSQualifiedNamedElement parent = getNamespaceParent(element);
    return parent != null ? JSNamedTypeFactory.buildProvidedNamespace(parent, true, null) : null;
  }

  /**
   * ActionScript variant of {@link JSPsiImplUtils#getNamespace(JSNamedElement)}.
   */
  public static @Nullable JSQualifiedName getNamespace(final @NotNull JSNamedElement element) {
    JSQualifiedName result = JSPsiImplUtils.getPrefixFromName(element);
    JSNamespace namespaceFromParent = getNamespaceFromParent(element);
    if (namespaceFromParent != null && !namespaceFromParent.isLocal()) {
      result = JSQualifiedNameImpl.concat(namespaceFromParent.getQualifiedName(), result);
    }
    return result;
  }

  /**
   * ActionScript variant of {@link JSCachingNamespaceOwner#calculateSymbolNamespace()}.
   */
  public static @NotNull JSNamespace calculateSymbolNamespace(@NotNull JSCachingNamespaceOwner element) {
    JSQualifiedName name = JSPsiImplUtils.getPrefixFromName(element);
    JSNamespace parentNamespace = getNamespaceFromParent(element);
    if (parentNamespace != null) {
      name = JSQualifiedNameImpl.concat(parentNamespace.getQualifiedName(), name);
    }
    boolean isStrict = parentNamespace != null;
    final PsiElement declarationScope = PsiTreeUtil.getContextOfType(element, JSExecutionScope.class, JSClass.class);
    boolean isLocal = (parentNamespace != null && parentNamespace.isLocal())
                      || JSUseScopeProvider.getUseScopeElement(element) != null;
    if (isLocal) {
      PsiComment comment = JSDocumentationUtils.findDocComment(element);
      if (comment instanceof JSDocComment docComment) {
        isLocal = !(docComment.isClassExplicitly() || docComment.getExplicitName() != null);
      }
    }
    if (declarationScope instanceof JSFile || declarationScope instanceof JSEmbeddedContent || declarationScope instanceof JSFunction) {
      isStrict = true;
    }

    return JSNamedTypeFactory.createNamespace(name, JSSymbolUtil.getContext(element, element.useTypesFromJSDoc()), element, isStrict, true,
                                              isLocal);
  }

  /**
   * ActionScript variant of {@link JSCachingNamespaceOwner#calculateNamespaceExplicitlyDeclared()}.
   */
  public static boolean calculateNamespaceExplicitlyDeclared(@NotNull JSCachingNamespaceOwner element) {
    final PsiElement declarationScope = PsiTreeUtil.getContextOfType(element, JSExecutionScope.class, JSClass.class);
    if (declarationScope instanceof JSFile || declarationScope instanceof JSEmbeddedContent || declarationScope instanceof JSFunction) {
      return true;
    }

    JSQualifiedNamedElement parent = getNamespaceParent(element);
    return parent != null && getNamespaceFromParent(element) != null && parent.isNamespaceExplicitlyDeclared();
  }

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

  /**
   * Returns the type of the AS type element after the colon.
   */
  public static @Nullable JSType getTypeFromDeclaration(@NotNull JSElement element) {
    return getTypeFromElement(getTypeElementFromDeclaration(element), element);
  }

  /**
   * Returns the type of the AS type element after the colon, else the type from the JSDoc comment.
   */
  public static @Nullable JSType getExplicitlyDeclaredType(@NotNull JSVariable variable) {
    JSType type = getTypeFromElement(getTypeElementFromDeclaration(variable), variable);
    if (type != null) return type;
    return JSDocumentationUtils.findTypeFromComments(variable);
  }

  public static boolean isDeprecatedFromAttribute(@NotNull JSAttributeListOwner owner) {
    JSAttributeList attributeList = owner.getAttributeList();

    if (attributeList != null) {
      JSAttribute deprecatedAttr = findAttributeByName(attributeList, "Deprecated");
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

    PsiElement[] statements = JSStubBasedPsiTreeUtil.getChildrenByType(file, ActionScriptTokenSets.SOURCE_ELEMENTS);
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

  /**
   * Returns the source element of an ActionScript top-level element from a library.
   * Unlike {@link JSPsiImplUtils#findTopLevelNavigatableElement}, it finds the element in the package statement and the MXML class.
   */
  public static @NotNull PsiElement findTopLevelNavigatableElement(@NotNull JSQualifiedNamedElement jsClass) {
    if (DumbService.getInstance(jsClass.getProject()).isDumb()) return jsClass;

    PsiElement sourceElement = findTopLevelNavigatableElementWithSource(jsClass, null);
    if (sourceElement != null) {
      return sourceElement;
    }
    return jsClass;
  }

  public static @Nullable PsiElement findTopLevelNavigatableElementWithSource(final @NotNull JSQualifiedNamedElement jsClass,
                                                                              @Nullable Consumer<? super JSQualifiedNamedElement> candidatesConsumer) {
    if (candidatesConsumer != null) candidatesConsumer.consume(jsClass);

    final PsiFile containingFile = jsClass.getContainingFile();
    final VirtualFile vFile = containingFile == null ? null : containingFile.getVirtualFile();
    ProjectFileIndexSupport fileIndex;
    if (vFile != null && ((fileIndex = ProjectFileIndexSupport.getInstance(jsClass.getProject())).isInSourceContent(vFile) ||
                          fileIndex.isInLibrarySource(vFile))) {
      return jsClass;
    }

    PsiElement sourceElement = findNavigatableElementForLibraryClass(jsClass);
    if (sourceElement != null) {
      return sourceElement;
    }

    GlobalSearchScope searchScope = JSResolveUtil.getResolveScope(jsClass);
    final String qName = jsClass.getQualifiedName();
    if (qName == null) return null;
    final Collection<JSQualifiedNamedElement> candidates =
      StubIndexSupport.getInstance().getElements(JSIndexKeys.JS_QUALIFIED_ELEMENT_INDEX_KEY, qName, jsClass.getProject(), searchScope,
                                                 JSQualifiedNamedElement.class);
    for (Iterator<JSQualifiedNamedElement> i = candidates.iterator(); i.hasNext(); ) {
      if (!qName.equals(i.next().getQualifiedName())) {
        i.remove();
      }
    }

    for (JSQualifiedNamedElement candidate : candidates) {
      if (candidate == jsClass) continue;

      if (candidatesConsumer != null) candidatesConsumer.consume(candidate);

      PsiElement candidateSourceElement = findNavigatableElementForLibraryClass(candidate);
      if (candidateSourceElement != null) {
        return candidateSourceElement;
      }
    }
    return null;
  }

  private static @Nullable PsiElement findNavigatableElementForLibraryClass(JSQualifiedNamedElement jsClass) {
    PsiElement sourceElement = findActionScriptSourceForLibraryClass(jsClass);
    return sourceElement != null ? sourceElement : findMxmlSourceForLibraryClass(jsClass);
  }

  /**
   * Finds the MXML or FXG source file of a library class in the source roots of its libraries and SDKs.
   * The JavaScript lookup finds only the {@code .as} source files.
   */
  private static @Nullable PsiElement findMxmlSourceForLibraryClass(@NotNull JSQualifiedNamedElement jsClass) {
    PsiFile containingFile = jsClass.getContainingFile();
    VirtualFile vFile = containingFile == null ? null : containingFile.getVirtualFile();
    if (vFile == null) return null;
    ProjectFileIndex fileIndex = ProjectFileIndex.getInstance(jsClass.getProject());
    if (fileIndex.getClassRootForFile(vFile) == null) return null;

    String qName = jsClass.getQualifiedName();
    String packageName = qName == null ? null : StringUtil.getPackageName(qName);
    String relativePath = StringUtil.isEmpty(packageName) ? jsClass.getName() : packageName.replace('.', '/') + '/' + jsClass.getName();
    for (OrderEntry entry : fileIndex.getOrderEntriesForFile(vFile)) {
      if (!(entry instanceof LibraryOrSdkOrderEntry)) continue;
      for (VirtualFile root : entry.getFiles(OrderRootType.SOURCES)) {
        VirtualFile source = root.findFileByRelativePath(relativePath + FlexSupportLoader.MXML_FILE_EXTENSION_DOT);
        if (source == null) source = root.findFileByRelativePath(relativePath + FlexSupportLoader.FXG_FILE_EXTENSION_DOT);
        if (source == null) continue;
        PsiFile psiSource = jsClass.getManager().findFile(source);
        if (psiSource instanceof XmlFile xmlFile) {
          PsiElement xmlBackedClass = XmlBackedJSClassFactory.getXmlBackedClass(xmlFile);
          if (xmlBackedClass != null) return xmlBackedClass;
        }
      }
    }
    return null;
  }

  private static @Nullable PsiElement findActionScriptSourceForLibraryClass(JSQualifiedNamedElement jsClass) {
    return ProjectFileIndexSupport.getInstance(jsClass.getProject()).findNavigatableElementForLibraryClass(jsClass, (VirtualFile source) -> {
        PsiFile psiSource = jsClass.getManager().findFile(source);

        if (psiSource instanceof JSFile) {
          JSPackageStatement statement = findPackageStatement((JSFile)psiSource);

          if (statement != null) {
            for (JSSourceElement el : statement.getStatements()) {
              if (el.getClass() == jsClass.getClass() && Objects.equals(jsClass.getName(), el.getName())) {
                return el;
              }
              if (jsClass instanceof JSVariable && el instanceof JSNamespaceDeclaration) {
                if (Objects.equals(jsClass.getQualifiedName(), ((JSNamespaceDeclaration)el).getQualifiedName())) {
                  return el;
                }
              }
            }
          }
          return psiSource;
        }

        return null;
      }, (VirtualFile source) -> null);
  }

  public static void doRenameParentDirectoryIfNeeded(VirtualFile file, String name, Object requestor) throws IOException {
    VirtualFile directory = file.isDirectory() ? file : file.getParent();
    if (!name.equals(directory.getName())) {
      directory.rename(requestor, name);
    }
  }

  /**
   * @see #QUALIFIED_NAME_HASHING_STRATEGY
   */
  public static boolean isTheSameClass(PsiElement typeSource, JSQualifiedNamedElement jsClass) {
    if (typeSource == jsClass) return true;
    if (!(typeSource instanceof JSClass) || !(jsClass instanceof JSClass)) {
      return false;
    }

    final String qName = ((JSClass)typeSource).getQualifiedName();
    boolean sameQNames = qName != null && qName.equals(jsClass.getQualifiedName());

    if (!sameQNames) {
      return false;
    }

    typeSource = typeSource.getNavigationElement();
    jsClass = (JSClass)jsClass.getNavigationElement();
    VirtualFile virtualFile1 = PsiUtilCore.getVirtualFile(typeSource);
    VirtualFile virtualFile2 = PsiUtilCore.getVirtualFile(jsClass);
    if (virtualFile1 == null || virtualFile2 == null) {
      return false;
    }

    if (Comparing.equal(virtualFile1, virtualFile2)) {
      return true;
    }

    PsiFile psiFile1 = typeSource.getContainingFile().getOriginalFile();
    PsiFile psiFile2 = jsClass.getContainingFile().getOriginalFile();

    if (JSResolveUtil.isFromPredefinedFile(psiFile1) ||
        JSResolveUtil.isFromPredefinedFile(psiFile2) ||
        !virtualFile1.isValid() ||
        !virtualFile2.isValid()) {
      // we do not want to distinguish our supplied ECMAScript defs file from flash player ones
      return true;
    }

    VirtualFile parent1 = virtualFile1.getParent();
    VirtualFile parent2 = virtualFile2.getParent();
    if (parent1 == null || parent2 == null) {
      return true;
    }

    ProjectFileIndexSupport index = ProjectFileIndexSupport.getInstance(jsClass.getProject());
    boolean parent1InModule = index.isInContent(parent1);
    boolean parent2InModule = index.isInContent(parent2);
    if (parent1InModule && parent2InModule) return false;

    return (parent1InModule || index.isInLibrary(parent1)) && (parent2InModule || index.isInLibrary(parent2));
  }

  public static final Hash.Strategy<JSQualifiedNamedElement> QUALIFIED_NAME_HASHING_STRATEGY =
    new Hash.Strategy<>() {
      @Override
      public int hashCode(@Nullable JSQualifiedNamedElement object) {
        return object == null || object.getQualifiedName() == null ? 0 : object.getQualifiedName().hashCode();
      }

      @Override
      public boolean equals(@Nullable JSQualifiedNamedElement o1, @Nullable JSQualifiedNamedElement o2) {
        if (o1 == o2) {
          return true;
        }
        if (o1 == null || o2 == null) {
          return false;
        }
        return Objects.equals(o1.getQualifiedName(), o2.getQualifiedName());
      }
    };

  public static boolean isAttributeReference(@NotNull JSReferenceExpression expression) {
    return expression.getNode().findChildByType(JSTokenTypes.AT) != null;
  }

  public static @Nullable JSReferenceExpression getNamespaceElement(@NotNull JSReferenceExpression expression) {
    ASTNode node = expression.getNode().findChildByType(JSElementTypes.E4X_NAMESPACE_REFERENCE);
    return node == null ? null : getNamespaceReference((JSE4XNamespaceReference)node.getPsi());
  }

  public static @Nullable JSReferenceExpression getNamespaceReference(@NotNull JSReferenceExpression expression) {
    return expression.getParent() instanceof JSE4XNamespaceReference parent ? getNamespaceReference(parent) : getNamespaceElement(expression);
  }

  public static @Nullable JSReferenceExpression getNamespaceReference(@NotNull JSE4XNamespaceReference reference) {
    ASTNode node = reference.getNode().findChildByType(JSElementTypes.REFERENCE_EXPRESSION);
    return node == null ? null : (JSReferenceExpression)node.getPsi();
  }

  /**
   * Returns the type of an AS type element. The type {@code Array} takes its element type from the {@code ArrayElementType} metadata tag.
   */
  public static @Nullable JSType getTypeFromElement(@Nullable PsiElement typeElement, @NotNull JSElement element) {
    JSType type = JSPsiImplUtils.getTypeFromElement(typeElement, element);
    if (type instanceof JSArrayType arrayType && arrayType.isPrimitive() &&
        element instanceof JSAttributeListOwner owner && owner.getAttributeList() != null) {
      String elementType = getArrayElementTypeFromAnnotation(owner.getAttributeList());
      if (!StringUtil.isEmpty(elementType)) {
        JSTypeSource typeSource = JSTypeSourceFactory.createTypeSource(element, true);
        return new JSArrayTypeImpl(JSTypeParser.createType(element.getProject(), elementType, typeSource), typeSource);
      }
    }
    return type;
  }

  public static @Nullable String getArrayElementTypeFromAnnotation(@NotNull JSAttributeList attributeList) {
    String type = getTypeFromAnnotationParameter(attributeList, "ArrayElementType", null);
    return type != null ? type : getTypeFromAnnotationParameter(attributeList, "ArrayElementType", "elementType");
  }

  public static @Nullable String getTypeFromAnnotationParameter(@NotNull JSAttributeList attributeList, @NotNull String annotationName,
                                                                @Nullable String annotationParameter) {
    String arrayType = null;
    final JSAttribute[] byName = getAttributesByName(attributeList, annotationName);
    if (byName.length > 0) {
      final JSAttributeNameValuePair jsAttributeNameValuePair = byName[0].getValueByName(annotationParameter);
      arrayType = jsAttributeNameValuePair != null ? jsAttributeNameValuePair.getSimpleValue() : null;
    }
    return arrayType;
  }

  public static JSAttribute @NotNull [] getAttributes(@Nullable JSAttributeList attributeList) {
    return attributeList instanceof ActionScriptAttributeListImpl list ? list.getAttributes() : JSAttribute.EMPTY_ARRAY;
  }

  public static JSAttribute @NotNull [] getAttributesByName(@Nullable JSAttributeList attributeList, @NotNull String name) {
    return attributeList instanceof ActionScriptAttributeListImpl list ? list.getAttributesByName(name) : JSAttribute.EMPTY_ARRAY;
  }

  public static @Nullable JSAttribute findAttributeByName(@Nullable JSAttributeList attributeList, @NotNull String name) {
    return attributeList instanceof ActionScriptAttributeListImpl list ? list.findAttributeByName(name) : null;
  }
}
