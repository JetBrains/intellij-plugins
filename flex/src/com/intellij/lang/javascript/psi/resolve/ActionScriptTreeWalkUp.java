// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.psi.resolve;

import com.intellij.ide.highlighter.XmlFileType;
import com.intellij.lang.javascript.flex.FlexSupportLoader;
import com.intellij.lang.javascript.psi.JSArrayLiteralExpression;
import com.intellij.lang.javascript.psi.JSBlockStatement;
import com.intellij.lang.javascript.psi.JSCaseClause;
import com.intellij.lang.javascript.psi.JSElement;
import com.intellij.lang.javascript.psi.JSExecutionScope;
import com.intellij.lang.javascript.psi.JSExpressionCodeFragment;
import com.intellij.lang.javascript.psi.JSFile;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSIfStatement;
import com.intellij.lang.javascript.psi.JSNamedElement;
import com.intellij.lang.javascript.psi.JSObjectLiteralExpression;
import com.intellij.lang.javascript.psi.JSStatement;
import com.intellij.lang.javascript.psi.JSSwitchStatement;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.XmlBackedJSClass;
import com.intellij.lang.javascript.psi.ecmal4.XmlBackedJSClassFactory;
import com.intellij.lang.javascript.psi.ecmal4.XmlBackedJSClassProvider;
import com.intellij.lang.javascript.psi.resolve.processors.JSResolveProcessor;
import com.intellij.openapi.progress.ProgressManager;
import com.intellij.openapi.util.Key;
import com.intellij.psi.FileViewProvider;
import com.intellij.psi.MultiplePsiFilesPerDocumentFileViewProvider;
import com.intellij.psi.PsiDirectory;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.ResolveState;
import com.intellij.psi.util.CachedValueProvider;
import com.intellij.psi.util.CachedValuesManager;
import com.intellij.psi.util.ParameterizedCachedValue;
import com.intellij.psi.util.ParameterizedCachedValueProvider;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.psi.xml.XmlDocument;
import com.intellij.psi.xml.XmlElement;
import com.intellij.psi.xml.XmlFile;
import com.intellij.psi.xml.XmlTag;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The ActionScript variant of {@link JSResolveUtil#treeWalkUp}.
 * It also processes the declarations of an MXML class when the walk leaves an injected ActionScript file,
 * and the global declarations of an XML file, such as an MXML file, a compiler configuration or a manifest.
 */
public final class ActionScriptTreeWalkUp {
  private static final Key<ParameterizedCachedValue<PsiElement[], PsiElement>> CHILDREN_TO_PROCESS_KEY =
    Key.create("actionscript.children.to.process");

  private static final ParameterizedCachedValueProvider<PsiElement[], PsiElement> CHILDREN_TO_PROCESS_PROVIDER =
    element -> {
      PsiElement[] children =
        element instanceof JSSwitchStatement ? ((JSSwitchStatement)element).getAllStatementListItems() : element.getChildren();
      return new CachedValueProvider.Result<>(children, element);
    };

  private enum Result {
    RETURN,
    RETURN_AFTER_POST_PROCESSING,
    CONTINUE
  }

  private ActionScriptTreeWalkUp() {
  }

  public static void treeWalkUp(@NotNull JSResolveProcessor processor, PsiElement elt, PsiElement lastParent, PsiElement place) {
    boolean wasWalkingUpTree = processor instanceof JSResolveProcessorEx processorEx && processorEx.setWalkingUpTree(true);
    treeWalkUp(processor, elt, lastParent, place, null);
    if (processor instanceof JSResolveProcessorEx processorEx) processorEx.setWalkingUpTree(wasWalkingUpTree);
  }

  public static void treeWalkUp(@NotNull JSResolveProcessor processor,
                                PsiElement elt,
                                PsiElement lastParent,
                                PsiElement place,
                                @Nullable PsiElement terminatingParent) {
    boolean isExecutionScopeChanged = false;

    while (true) {
      ProgressManager.checkCanceled();
      if (elt == null || elt instanceof PsiDirectory) return;
      if (elt instanceof JSExecutionScope) isExecutionScopeChanged = true;

      // the context of a method in an MXML script is the MXML class, but the walk must visit the file with the import statements
      PsiElement parentElement = elt instanceof JSFunction && elt.getParent() instanceof JSFile file ? file : elt.getContext();

      Result result =
        processSiblingsForElement(processor, elt, lastParent, place, terminatingParent, parentElement, isExecutionScopeChanged);
      if (result == Result.RETURN) return;
      boolean finish = result == Result.RETURN_AFTER_POST_PROCESSING;

      if (elt instanceof PsiFile) {
        parentElement = processFileElement(processor, elt, place, parentElement);
      }

      if (finish) return;
      lastParent = elt;
      elt = parentElement;
    }
  }

  private static @NotNull Result processSiblingsForElement(@NotNull JSResolveProcessor processor,
                                                           @NotNull PsiElement elt,
                                                           PsiElement lastParent,
                                                           PsiElement place,
                                                           PsiElement terminatingParent,
                                                           PsiElement parentElement,
                                                           boolean isExecutionScopeChanged) {
    final boolean parentIsClass = parentElement instanceof JSClass;
    PsiElement[] children = getSiblingsToProcess(elt, parentElement, isExecutionScopeChanged);

    int initialIndex = indexOfElement(elt, children);

    int index = initialIndex;
    PsiElement cur = elt;

    do {
      ProgressManager.checkCanceled();
      PsiElement actualLastParent = cur == elt ? lastParent : null;
      if ((cur instanceof JSElement || cur instanceof XmlElement) &&
          !cur.processDeclarations(processor, ResolveState.initial(), actualLastParent, place)) {
        return Result.RETURN;
      }
      if (terminatingParent == cur) {
        return Result.RETURN_AFTER_POST_PROCESSING;
      }

      if (cur instanceof PsiFile || parentIsClass) break;
      if (cur instanceof JSStatement && parentElement instanceof JSIfStatement) {
        // Do not try to resolve variables from then branch in else branch.
        break;
      }
      if (parentElement instanceof JSObjectLiteralExpression || parentElement instanceof JSArrayLiteralExpression) {
        break; // optimization
      }

      if (index == -1) {
        cur = cur.getPrevSibling();
      }
      else if (index == initialIndex + 1) {
        cur = null;
      }
      else if (index == 0) {
        index = children.length - 1;
        cur = index > initialIndex ? children[index] : null;
      }
      else {
        cur = children[--index];
      }
    }
    while (cur != null);

    return Result.CONTINUE;
  }

  private static PsiElement processFileElement(@NotNull JSResolveProcessor processor,
                                               @NotNull PsiElement elt,
                                               @NotNull PsiElement place,
                                               final @Nullable PsiElement parentElement) {
    if (elt instanceof XmlFile xmlFile) {
      processXmlFile(processor, xmlFile, place);

      if (parentElement != null) {
        // force parentElement to be only outer file to avoid processing an outer file when injecting HTML
        return parentElement.getContainingFile();
      }
    }
    else if (elt instanceof JSFile) {
      if (parentElement != null) {
        XmlTag tag = PsiTreeUtil.getParentOfType(parentElement, XmlTag.class);

        if (tag != null) {
          final PsiFile containingFile = parentElement.getContainingFile();

          while (tag != null) {
            for (XmlBackedJSClassProvider provider : XmlBackedJSClassProvider.EP_NAME.getExtensionList()) {
              if (provider.canCreateClassFromTag(tag)) {
                XmlBackedJSClass clazz = XmlBackedJSClassFactory.getInstance().getXmlBackedClass(tag);
                if (!clazz.processOuterDeclarations(processor)) return null;
                clazz.processDeclarations(processor, ResolveState.initial(), clazz, place);
                return null;
              }
            }

            tag = PsiTreeUtil.getParentOfType(tag, XmlTag.class);
          }

          return containingFile;
        }
        else {
          PsiElement topReasonableParent = PsiTreeUtil.getParentOfType(parentElement, PsiFile.class, JSExecutionScope.class);
          if (topReasonableParent instanceof PsiFile psiFile) {
            FileViewProvider provider = psiFile.getViewProvider();
            if (provider instanceof MultiplePsiFilesPerDocumentFileViewProvider &&
                topReasonableParent == provider.getPsi(provider.getBaseLanguage())) {
              return null; // avoid climbing in files with unknown injection structure (WEB-6992)
            }
          }
        }
      }
      else {
        return JSResolveUtil.getContext(elt);
      }
    }
    else {
      if (parentElement != null) {
        // force parentElement to be only outer file to avoid processing all outer file elements
        return parentElement.getContainingFile();
      }
    }

    if (!(elt instanceof JSExpressionCodeFragment) && parentElement == null) {
      return null;
    }

    return parentElement;
  }

  private static void processXmlFile(@NotNull JSResolveProcessor processor, @NotNull XmlFile xmlFile, @NotNull PsiElement place) {
    if (FlexSupportLoader.isFlexMxmFile(xmlFile)) {
      ActionScriptResolveUtil.processAllGlobalsInXmlFile(processor, xmlFile, place);
    }
    else {
      XmlDocument document = xmlFile.getDocument();
      if (document != null && document.getRootTag() != null && xmlFile.getFileType() == XmlFileType.INSTANCE) {
        ActionScriptResolveUtil.processAllGlobalsInXmlFile(processor, xmlFile, place);
      }
    }
  }

  private static int indexOfElement(@NotNull PsiElement elt, PsiElement @Nullable [] children) {
    int initialIndex = -1;
    if (children != null && children.length > 0) {
      initialIndex = 0;
      for (PsiElement el : children) {
        if (el == elt) break;
        ++initialIndex;
      }
    }
    return initialIndex;
  }

  private static PsiElement @Nullable [] getSiblingsToProcess(PsiElement element, PsiElement parent, boolean isExecutionScopeChanged) {
    if (!(parent instanceof JSFile ||
          parent instanceof JSBlockStatement && (isExecutionScopeChanged || parent.getParent() instanceof JSNamedElement) ||
          parent instanceof JSSwitchStatement && element instanceof JSCaseClause)) {
      return null;
    }

    return CachedValuesManager.getManager(parent.getProject())
      .getParameterizedCachedValue(parent, CHILDREN_TO_PROCESS_KEY, CHILDREN_TO_PROCESS_PROVIDER, false, parent);
  }
}
