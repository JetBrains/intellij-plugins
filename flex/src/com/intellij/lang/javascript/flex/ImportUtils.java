package com.intellij.lang.javascript.flex;

import com.intellij.codeInsight.FileModificationService;
import com.intellij.lang.actionscript.psi.ActionScriptPsiImplUtil;
import com.intellij.lang.javascript.DialectDetector;
import com.intellij.lang.javascript.JSTokenTypes;
import com.intellij.lang.javascript.dialects.JSDialectSpecificHandlersFactory;
import com.intellij.lang.javascript.formatter.JSCodeStyleSettings;
import com.intellij.lang.javascript.psi.JSBlockStatement;
import com.intellij.lang.javascript.psi.JSCallExpression;
import com.intellij.lang.javascript.psi.JSElement;
import com.intellij.lang.javascript.psi.JSExpressionStatement;
import com.intellij.lang.javascript.psi.JSFile;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSFunctionExpression;
import com.intellij.lang.javascript.psi.JSParameter;
import com.intellij.lang.javascript.psi.JSParenthesizedExpression;
import com.intellij.lang.javascript.psi.JSRecursiveElementVisitor;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.JSSourceElement;
import com.intellij.lang.javascript.psi.JSStatement;
import com.intellij.lang.javascript.psi.JSVarStatement;
import com.intellij.lang.javascript.psi.JSVariable;
import com.intellij.lang.javascript.psi.ecmal4.ActionScriptElementVisitor;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSImportStatement;
import com.intellij.lang.javascript.psi.ecmal4.JSNamespaceDeclaration;
import com.intellij.lang.javascript.psi.ecmal4.JSPackageStatement;
import com.intellij.lang.javascript.psi.ecmal4.JSQualifiedNamedElement;
import com.intellij.lang.javascript.psi.ecmal4.JSUseNamespaceDirective;
import com.intellij.lang.javascript.psi.ecmal4.XmlBackedJSClass;
import com.intellij.lang.javascript.psi.impl.JSChangeUtil;
import com.intellij.lang.javascript.psi.impl.JSPsiElementFactory;
import com.intellij.lang.javascript.psi.impl.JSPsiImplUtils;
import com.intellij.lang.javascript.psi.impl.JSReferenceExpressionImpl;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.JSImportHandlingUtil;
import com.intellij.lang.javascript.psi.resolve.JSResolveResult;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.lang.javascript.refactoring.FormatFixer;
import com.intellij.lang.javascript.validation.fixes.MarkerPsiElementPointer;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Comparing;
import com.intellij.openapi.util.Computable;
import com.intellij.openapi.util.Pair;
import com.intellij.openapi.util.Ref;
import com.intellij.openapi.util.TextRange;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.psi.PsiComment;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiWhiteSpace;
import com.intellij.psi.ResolveResult;
import com.intellij.psi.SmartPointerManager;
import com.intellij.psi.SmartPsiElementPointer;
import com.intellij.psi.codeStyle.CodeStyleManager;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.psi.util.PsiUtilCore;
import com.intellij.psi.xml.XmlFile;
import com.intellij.util.ArrayUtil;
import com.intellij.util.Function;
import com.intellij.util.IncorrectOperationException;
import org.jetbrains.annotations.NonNls;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * @author Maxim.Mossienko
 */
public final class ImportUtils {
  private static final @NonNls String CDATA = "<![CDATA[";
  private static final @NonNls String CDATA_END = "]]>";

  private static final Logger LOG = Logger.getInstance(ImportUtils.class.getName());
  private static final Function<PsiElement,Boolean> ourFilter =
    psiElement -> psiElement instanceof PsiComment || psiElement instanceof JSImportStatement;

  private static @Nullable PsiElement findLBrace(final JSElement holder) {
    for (PsiElement child = holder.getFirstChild(); child != null; child = child.getNextSibling()) {
      if (child.getNode().getElementType() == JSTokenTypes.LBRACE) {
        return child;
      }
    }
    return null;
  }

  private static PsiElement specifyInsertionPlace(PsiElement insertBefore, String fqn) {
    JSImportStatement earlyImport = findEarlyImport(insertBefore);
    if (earlyImport == null) {
      return insertBefore;
    }

    PsiElement result = earlyImport;
    while (compareImports(fqn, earlyImport.getImportText()) > 0) {
      final PsiElement nextSibling = earlyImport.getNextSibling();
      if (nextSibling instanceof JSImportStatement) {
        earlyImport = (JSImportStatement)nextSibling;
        result = earlyImport;
      }
      else if (nextSibling instanceof PsiWhiteSpace &&
               nextSibling.getNextSibling() instanceof JSImportStatement) {
        earlyImport = (JSImportStatement)nextSibling.getNextSibling();
        result = nextSibling;
      }
      else {
        return nextSibling;
      }
    }
    return result;
  }

  public static void doImport(@NotNull PsiElement subject, final @NotNull String fqn, boolean qualifyReferenceIfNeeded) {
    assert fqn.contains(".") : "Qualified name belongs to default package: " + fqn;

    // TODO hack: ensure that injected PsiFiles-a in Mxml are up to date
    PsiElement context = subject.getContainingFile().getContext();
    if (context != null && context.getContainingFile() instanceof XmlFile) {
      MarkerPsiElementPointer p = new MarkerPsiElementPointer(PsiUtilCore.getOriginalElement(subject, subject.getClass()));
      XmlBackedJSClassImpl.syncInjectedFiles((XmlFile)context.getContainingFile());
      if (!subject.isValid()) {
        subject = p.getElement();
      }
    }

    try {
      final Pair<? extends PsiElement, String> qualifiedElement = ActionScriptResolveUtil.getElementThatShouldBeQualified(subject, fqn);
      if (qualifiedElement != null) {
        if (!FileModificationService.getInstance().prepareFileForWrite(subject.getContainingFile())) return;
        qualifiedElement.first.replace(JSPsiElementFactory.createJSExpression(qualifiedElement.second, qualifiedElement.first));
        return;
      }

      JSReferenceExpression reference = PsiTreeUtil.getNonStrictParentOfType(subject, JSReferenceExpression.class);
      if (qualifyReferenceIfNeeded && reference != null && reference.getQualifier() == null) {
        String referencedName = reference.getReferencedName();
        if (referencedName != null && JSResolveUtil.shortReferenceIsAmbiguousOrUnequal(referencedName, reference, fqn, null)) {
          subject = reference.replace(JSPsiElementFactory.createJSExpression(fqn, reference));
          reference = PsiTreeUtil.getNonStrictParentOfType(subject, JSReferenceExpression.class);
        }
      }

      if (reference != null) {
        if (fqn.equals(JSImportHandlingUtil.resolveTypeName(reference.getReferencedName(), reference))) return;
        for (ResolveResult resolveResult : reference.multiResolve(false)) {
          if (resolveResult instanceof JSResolveResult &&
              resolveResult.getElement() instanceof JSQualifiedNamedElement &&
              fqn.equals(((JSQualifiedNamedElement)resolveResult.getElement()).getQualifiedName()) &&
              ActionScriptResolveUtil.getActionScriptImport((JSResolveResult)resolveResult) != null) {
            return;
          }
        }
      }

      final FormatFixer fixer = insertImportStatements(subject, Collections.singletonList(fqn));
      if (fixer != null) {
        fixer.fixFormat();
      }
    }
    catch (IncorrectOperationException ex) {
      LOG.error(ex);
    }
  }

  public static @Nullable FormatFixer insertImportStatements(PsiElement place, Collection<String> fqns) {
    if (fqns.isEmpty()) return null;
    JSElement holderComputed = computeImportHolder(place);
    if (holderComputed == null) return null;
    PsiFile file = holderComputed.getContainingFile();
    Project project = file.getProject();
    Document document = file.getViewProvider().getDocument();
    SmartPsiElementPointer<PsiElement> pointer = SmartPointerManager.getInstance(project).createSmartPsiElementPointer(place);
    PsiDocumentManager.getInstance(project).doPostponedOperationsAndUnblockDocument(document);
    place = pointer.getElement();
    if (place == null || !place.isValid()) return null;
    holderComputed = computeImportHolder(place);
    if (holderComputed == null) return null;
    String textToInsert = createImportBlock(file, fqns);

    Pair<PsiElement, Boolean/*before*/> insertionPlace = getImportInsertionPlace(holderComputed);

    final int offset;
    final String prefix;
    final String suffix;
    if (insertionPlace == null) {
      offset = 0;
      prefix = "\n";
      suffix = "";
    }
    else {
      if (!insertionPlace.second && insertionPlace.first.getNextSibling() != null) {
        insertionPlace = Pair.create(insertionPlace.first.getNextSibling(), true);
      }

      if (insertionPlace.second) {
        PsiElement insertBefore =
          fqns.size() == 1 ? specifyInsertionPlace(insertionPlace.first, fqns.iterator().next()) : insertionPlace.first;
        if (insertBefore != null) {
          offset = insertBefore.getTextRange().getStartOffset();
          prefix =
            insertBefore.getPrevSibling() == null && file.getContext() == null || insertBefore.getPrevSibling() instanceof PsiWhiteSpace
            ? ""
            : "\n";
          suffix = insertBefore instanceof PsiWhiteSpace ? "" : " ";
        }
        else {
          offset = file.getTextLength();
          prefix = "\n";
          suffix = "";
        }
      }
      else {
        if (insertionPlace.first.getNextSibling() == null && hasCDATA(insertionPlace.first) && hasCDATAEnd(insertionPlace.first)) {
          offset = insertionPlace.first.getTextRange().getStartOffset() + insertionPlace.first.getText().indexOf(CDATA_END);
          prefix = "\n";
          suffix = "";
        }
        else {
          offset = insertionPlace.first.getTextRange().getEndOffset();
          prefix = "";
          suffix = "";
        }
      }
    }

    textToInsert = prefix + textToInsert + suffix;
    document.insertString(offset, textToInsert);

    PsiDocumentManager.getInstance(project).commitDocument(document);
    return FormatFixer.create(file, TextRange.from(offset, textToInsert.length()), FormatFixer.Mode.Reformat);
  }

  private static JSElement computeImportHolder(PsiElement place) {
    Computable<JSElement> importHolder = getImportHolder(place, false, JSPackageStatement.class, JSFile.class);
    if (importHolder == null) { // importHolder is null when completing js2 class name from js code
      return null;
    }

    final JSElement holderComputed = importHolder.compute();
    return holderComputed;
  }

  private static JSElement getAnonymousEventHandlerBody(JSFile injectedFile) {
    // TODO more elegant way?!
    if (injectedFile.getFirstChild() instanceof JSExpressionStatement expressionStatement) {
      if (expressionStatement.getExpression() instanceof JSCallExpression callExpression) {
        if (callExpression.getMethodExpression() instanceof JSParenthesizedExpression parenthesizedExpression) {
          if (parenthesizedExpression.getInnerExpression() instanceof JSFunctionExpression) {
            return ((JSFunctionExpression)parenthesizedExpression.getInnerExpression()).getBlock();
          }
        }
      }
    }
    assert false : "Couldn't find anonymous event handler body: " + injectedFile;
    return null;
  }


  private static int compareImports(String qname1, String qname2) {
    // TODO keep certain classes at the top
    return Comparing.compare(qname1, qname2);
  }

  public static @Nullable Pair<PsiElement, Boolean /*before*/> getImportInsertionPlace(JSElement holder) {
    if (holder.getFirstChild() == null) {
      return null;
    }

    PsiElement insertionPlace;
    final boolean before;
    if (holder instanceof JSPackageStatement) {
      insertionPlace = findLBrace(holder);
      assert insertionPlace != null : "LBrace not found";
      before = false;
    }
    else if (holder instanceof JSFunction) {
      final JSBlockStatement block = PsiTreeUtil.getChildOfType(holder, JSBlockStatement.class);
      assert block != null : "Function block not found";
      insertionPlace = findLBrace(block);
      before = false;
    }
    else if (holder instanceof JSBlockStatement) {
      insertionPlace = findLBrace(holder);
      before = false;
    }
    else { //JSFile
      if (ActionScriptResolveUtil.isAnonymousEventHandlerTag((JSFile)holder)) {
        holder = getAnonymousEventHandlerBody((JSFile)holder);
        insertionPlace = findLBrace(holder);
        if (hasCDATA(insertionPlace.getNextSibling())) {
          insertionPlace = insertionPlace.getNextSibling();
        }
        before = false;
      }
      else {
        JSPackageStatement aPackage = PsiTreeUtil.getChildOfType(holder, JSPackageStatement.class);
        if (aPackage != null) {
          insertionPlace = aPackage;
          before = false;
        }
        else {
          insertionPlace = holder.getFirstChild();
          before = !hasCDATA(insertionPlace);
        }
      }
    }
    return Pair.create(insertionPlace, before);
  }

  private static boolean hasCDATA(@Nullable PsiElement element) {
    return element instanceof PsiWhiteSpace && element.getText().contains(CDATA);
  }

  private static boolean hasCDATAEnd(@Nullable PsiElement element) {
    return element instanceof PsiWhiteSpace && element.getText().contains(CDATA_END);
  }

  @SafeVarargs
  public static @Nullable Computable<JSElement> getImportHolder(@NotNull PsiElement origin,
                                                                boolean allowConditionalCompilationBlock,
                                                                Class<? extends JSElement> @NotNull ... classes) {
    if (origin instanceof XmlBackedJSClassImpl) {
      return new XmlBackedClassImportHolder((XmlBackedJSClassImpl)origin);
    }

    JSElement importHolder = getNonStrictParentOfTypeOrConditionalCompilationBlock(origin, allowConditionalCompilationBlock, classes);
    if (importHolder instanceof JSFunctionExpression &&
        (ActionScriptResolveUtil.isAnonymousEventHandlerTag((JSFile)importHolder.getContainingFile()) ||
         ActionScriptResolveUtil.isAnonymousEventHandlerAttribute((JSFile)importHolder.getContainingFile()))) {
      importHolder = ArrayUtil.contains(JSFile.class, classes) ? (JSElement)importHolder.getContainingFile() : null;
    }

    if (importHolder instanceof JSFile) {
      if (ActionScriptResolveUtil.isAnonymousEventHandlerAttribute((JSFile)importHolder)) {
        XmlBackedJSClass jsClass = ActionScriptResolveUtil.getXmlBackedClass((JSFile)importHolder);
        assert jsClass != null;
        return new XmlBackedClassImportHolder((XmlBackedJSClassImpl)jsClass);
      }
    }
    return importHolder != null ? new Wrapper(importHolder) : null;
  }

  @SafeVarargs
  private static @Nullable <T extends PsiElement> T getNonStrictParentOfTypeOrConditionalCompilationBlock(@NotNull PsiElement element,
                                                                                                          boolean allowBlock,
                                                                                                          Class<? extends T> @NotNull ... classes) {
    PsiElement run = element;
    while (run != null) {
      for (Class<? extends T> aClass : classes) {
        if (aClass.isInstance(run)) return (T)run;
      }
      if (allowBlock && isConditionalCompilationBlock(run)) return (T)run;
      if (run instanceof PsiFile) break;
      run = run.getParent();
    }

    return null;
  }

  private static boolean isConditionalCompilationBlock(PsiElement element) {
    if (!(element instanceof JSBlockStatement)) {
      return false;
    }
    JSAttributeList attributeList = PsiTreeUtil.getChildOfType(element, JSAttributeList.class);
    return ActionScriptPsiImplUtil.getConditionalCompileVariableReference(attributeList) != null;
  }


  public static String createImportBlock(PsiFile file, Collection<String> fqns) {
    List<String> sorted = new ArrayList<>(fqns);
    sorted.sort(ImportUtils::compareImports);

    String semicolon = JSCodeStyleSettings.getSemicolon(file);
    if (semicolon.isEmpty()) semicolon = " ";
    StringBuilder s = new StringBuilder();
    for (String fqn : sorted) {
      LOG.assertTrue(fqn.contains("."));
      s.append("import ").append(fqn).append(semicolon);
    }
    return s.toString();
  }

  public static @Nullable JSImportStatement findEarlyImport(@Nullable PsiElement startFrom) {
    for (PsiElement element = startFrom; element != null; element = element.getNextSibling()) {
      if (element instanceof JSImportStatement) {
        return (JSImportStatement)element;
      }
      if (element instanceof JSClass || element instanceof JSStatement || element instanceof JSFunction) {
        break;
      }
    }
    return null;
  }

  public static Pair<String, PsiElement> importAndShortenReference(String resolvedTypeName, PsiElement context, boolean allowImport, boolean allowShorten) {
    //the method works correctly only for ecma
    if (context != null && !DialectDetector.isActionScript(context)) return Pair.create(resolvedTypeName, context);

    if (resolvedTypeName == null || resolvedTypeName.indexOf('.') == -1) {
      if (resolvedTypeName != null) ensureUseNamespacePresentIfNeeded(null, resolvedTypeName, resolvedTypeName, context);
      return Pair.create(resolvedTypeName, context);
    }

    assert context.isValid();

    JSResolveUtil.GenericSignature signature = JSResolveUtil.extractGenericSignature(resolvedTypeName);
    if (signature != null) {
      resolvedTypeName = signature.elementType;
      Pair<String, PsiElement> genericType = importAndShortenReference(signature.genericType, context, allowImport, allowShorten);
      context = genericType.second;
      signature = new JSResolveUtil.GenericSignature(signature.elementType, genericType.first);
    }

    String shortTypeName = JSResolveUtil.getShortTypeName(resolvedTypeName, false);

    MarkerPsiElementPointer p = new MarkerPsiElementPointer(PsiUtilCore.getOriginalElement(context, context.getClass()));

    // TODO hack: ensure that injected PsiFiles-a in Mxml are up to date
    if (context.getContainingFile().getContext() != null) {
      XmlBackedJSClassImpl.syncInjectedFiles((XmlFile)context.getContainingFile().getContext().getContainingFile());
      if (context.isValid()) {
        p = new MarkerPsiElementPointer(PsiUtilCore.getOriginalElement(context, context.getClass()));
      }
      else {
        context = p.getElement();
      }
    }

    final ResolveResult[] results = JSReferenceExpressionImpl.resolveUnqualified(shortTypeName, context, Boolean.TRUE);
    if (results.length == 0) {
      if (allowImport && resolvedTypeName.indexOf('.') != -1) {
        doImport(context, resolvedTypeName, false);
        context = p.getElement();
      }
      ensureUseNamespacePresentIfNeeded(null, shortTypeName, resolvedTypeName, context);
      return Pair.create(JSResolveUtil.GenericSignature.build(allowShorten ? shortTypeName : resolvedTypeName, signature), context);
    }
    else if (results.length == 1 &&
             results[0].getElement() instanceof JSQualifiedNamedElement &&
             resolvedTypeName.equals(((JSQualifiedNamedElement)results[0].getElement()).getQualifiedName())) {
      ensureUseNamespacePresentIfNeeded(results[0], shortTypeName, resolvedTypeName, context);
      return Pair.create(JSResolveUtil.GenericSignature.build(allowShorten ? shortTypeName : resolvedTypeName, signature), context);
    }
    else {
      if (allowImport) {
        boolean needImport = resolvedTypeName.indexOf('.') != -1;
        for (ResolveResult result : results) {
          if (result.getElement() instanceof JSQualifiedNamedElement &&
               resolvedTypeName.equals(((JSQualifiedNamedElement)result.getElement()).getQualifiedName())) {
            needImport = false;
            break;
          }
        }
        if (needImport) {
          doImport(context, resolvedTypeName, false);
          context = p.getElement();
        }
      }

      ensureUseNamespacePresentIfNeeded(null, shortTypeName, resolvedTypeName, context);
      return Pair.create(JSResolveUtil.GenericSignature.build(resolvedTypeName, signature), context);
    }
  }

  public static void insertUseNamespaceIfNeeded(String qName, PsiElement context) {
    ensureUseNamespacePresentIfNeeded(null, JSResolveUtil.getShortTypeName(qName, true), qName, context);
  }

  private static void ensureUseNamespacePresentIfNeeded(ResolveResult r, final String shortTypeName, String qName, PsiElement context) {
    PsiElement elt;

    if (r == null) {
      if (shortTypeName.equals(qName)) {
        final ResolveResult[] resolveResults = JSReferenceExpressionImpl.resolveUnqualified(shortTypeName, context, Boolean.TRUE);
        if (resolveResults.length == 1) {
          elt = resolveResults[0].getElement();
        }
        else {
          elt = null;
        }
      }
      else {
        elt = JSDialectSpecificHandlersFactory.forElement(context).getClassResolver().findClassByQName(qName, context);
      }
    }
    else {
      elt = r.getElement();
    }

    if (elt instanceof JSNamespaceDeclaration || isNativeConst(elt)) {
      Computable<JSElement> importHolder = getImportHolder(context, false, JSPackageStatement.class, JSFile.class);
      final Ref<Boolean> hasUseNamespace = new Ref<>();

      if (importHolder != null) {
        class UseNamespaceVisitor extends JSRecursiveElementVisitor implements ActionScriptElementVisitor {
          @Override
          public void visitJSUseNamespaceDirective(@NotNull JSUseNamespaceDirective useNamespaceDirective) {
            ActionScriptElementVisitor.super.visitJSUseNamespaceDirective(useNamespaceDirective);
            JSReferenceExpression namespaceReference = useNamespaceDirective.getNamespaceReference();
            if (namespaceReference != null && namespaceReference.getText().equals(shortTypeName)) {
              hasUseNamespace.set(Boolean.TRUE);
            }
          }
        }
        importHolder.compute().accept(new UseNamespaceVisitor());

        if (hasUseNamespace.get() == null) {
          Pair<PsiElement, Boolean/*before*/> insertionPlaceInfo = getImportInsertionPlace(importHolder.compute());
          if (insertionPlaceInfo != null) {
            PsiElement insertionPlace = JSChangeUtil.findInsertionPlaceStartingFrom(insertionPlaceInfo.first, true, ourFilter);
            Project project = context.getProject();
            String s = "use namespace " + shortTypeName + JSCodeStyleSettings.getSemicolon(context);
            JSSourceElement statementFromText = JSPsiElementFactory.createJSSourceElement(s, insertionPlace);
            PsiElement psiElement = insertionPlace.getParent().addBefore(statementFromText, insertionPlace);
            CodeStyleManager.getInstance(project).reformatNewlyAddedElement(psiElement.getParent().getNode(), psiElement.getNode());
          }
        }
      }
    }
  }

  private static boolean isNativeConst(final @Nullable PsiElement elt) {
    // native public const flash.utils.flash_proxy:* = "http://www.adobe.com/2006/actionscript/flash/proxy";
    if (!(elt instanceof JSVariable) || elt instanceof JSParameter || !((JSVariable)elt).isConst()) return false;
    if (!elt.getContainingFile().getLanguage().isKindOf(FlexSupportLoader.ECMA_SCRIPT_L4)) return false;

    final PsiElement parent = elt.getParent();
    return parent instanceof JSVarStatement &&
           PsiTreeUtil.getDeepestFirst(parent).getNode().getElementType() == JSTokenTypes.NATIVE_KEYWORD;
  }

  private static class Wrapper implements Computable<JSElement> {
    private final @NotNull JSElement myElement;

    Wrapper(@NotNull JSElement element) {
      myElement = element;
    }

    @Override
    public JSElement compute() {
      return myElement;
    }

    @Override
    public boolean equals(Object o) {
      if (this == o) return true;
      if (o == null || getClass() != o.getClass()) return false;

      Wrapper that = (Wrapper)o;

      return myElement.equals(that.myElement);
    }

    @Override
    public int hashCode() {
      return myElement.hashCode();
    }

    @Override
    public String toString() {
      return "Wrapper [" + myElement + "]";
    }
  }

  private static class XmlBackedClassImportHolder implements Computable<JSElement> {
    private final @NotNull XmlBackedJSClassImpl myClass;

    XmlBackedClassImportHolder(@NotNull XmlBackedJSClassImpl aClass) {
      myClass = aClass;
    }

    @Override
    public JSElement compute() {
      try {
        return myClass.createOrGetFirstScriptTag();
      }
      catch (IncorrectOperationException ex) {
        LOG.error(ex);
      }
      return null;
    }

    @Override
    public boolean equals(Object o) {
      if (this == o) return true;
      if (o == null || getClass() != o.getClass()) return false;

      XmlBackedClassImportHolder that = (XmlBackedClassImportHolder)o;

      return myClass.equals(that.myClass);
    }

    @Override
    public int hashCode() {
      return myClass.hashCode();
    }
  }

  public static boolean needsImport(@NotNull JSQualifiedNamedElement contextElement, @Nullable String referencedPackageName) {
    String qName = contextElement.getQualifiedName();
    if (qName == null) {
      return false;
    }
    String contextPackageName = StringUtil.getPackageName(qName);
    return StringUtil.isNotEmpty(referencedPackageName) && JSPsiImplUtils.differentPackageName(contextPackageName, referencedPackageName);
  }

  public static boolean needsImport(@Nullable String contextPackage, @NotNull JSQualifiedNamedElement referencedElement) {
    String qName = referencedElement.getQualifiedName();
    if (qName == null) {
      return false;
    }
    String referencedPackageName = StringUtil.getPackageName(qName);
    return !referencedPackageName.isEmpty() && JSPsiImplUtils.differentPackageName(contextPackage, referencedPackageName);
  }
}
