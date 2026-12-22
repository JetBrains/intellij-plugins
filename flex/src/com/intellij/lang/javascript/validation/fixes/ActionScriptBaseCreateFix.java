// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.validation.fixes;

import com.intellij.codeInsight.FileModificationService;
import com.intellij.codeInsight.intention.HighPriorityAction;
import com.intellij.codeInsight.template.Expression;
import com.intellij.codeInsight.template.Result;
import com.intellij.codeInsight.template.Template;
import com.intellij.codeInsight.template.TemplateManager;
import com.intellij.codeInsight.template.impl.ConstantNode;
import com.intellij.codeInsight.template.impl.MacroCallNode;
import com.intellij.codeInsight.template.macro.MacroFactory;
import com.intellij.lang.ASTNode;
import com.intellij.lang.injection.InjectedLanguageManager;
import com.intellij.lang.javascript.JSTokenTypes;
import com.intellij.lang.javascript.dialects.JSDialectSpecificHandlersFactory;
import com.intellij.lang.javascript.evaluation.JSTypeEvaluationLocationProvider;
import com.intellij.lang.javascript.flex.ActionScriptDialectDetector;
import com.intellij.lang.javascript.flex.ImportUtils;
import com.intellij.lang.javascript.flex.XmlBackedJSClassImpl;
import com.intellij.lang.javascript.formatter.JSCodeStyleSettings;
import com.intellij.lang.javascript.psi.JSArgumentList;
import com.intellij.lang.javascript.psi.JSAssignmentExpression;
import com.intellij.lang.javascript.psi.JSBinaryExpression;
import com.intellij.lang.javascript.psi.JSBlockStatement;
import com.intellij.lang.javascript.psi.JSCallExpression;
import com.intellij.lang.javascript.psi.JSCatchBlock;
import com.intellij.lang.javascript.psi.JSCommonTypeNames;
import com.intellij.lang.javascript.psi.JSDefinitionExpression;
import com.intellij.lang.javascript.psi.JSElement;
import com.intellij.lang.javascript.psi.JSExecutionScope;
import com.intellij.lang.javascript.psi.JSExpression;
import com.intellij.lang.javascript.psi.JSExpressionStatement;
import com.intellij.lang.javascript.psi.JSExpressionWithOperationNode;
import com.intellij.lang.javascript.psi.JSField;
import com.intellij.lang.javascript.psi.JSFile;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSInitializerOwner;
import com.intellij.lang.javascript.psi.JSNewExpression;
import com.intellij.lang.javascript.psi.JSObjectLiteralExpression;
import com.intellij.lang.javascript.psi.JSParameter;
import com.intellij.lang.javascript.psi.JSParameterItem;
import com.intellij.lang.javascript.psi.JSPostfixExpression;
import com.intellij.lang.javascript.psi.JSPrefixExpression;
import com.intellij.lang.javascript.psi.JSProperty;
import com.intellij.lang.javascript.psi.JSRecordType;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.JSReturnStatement;
import com.intellij.lang.javascript.psi.JSStatement;
import com.intellij.lang.javascript.psi.JSThisExpression;
import com.intellij.lang.javascript.psi.JSType;
import com.intellij.lang.javascript.psi.JSTypeUtils;
import com.intellij.lang.javascript.psi.JSVarStatement;
import com.intellij.lang.javascript.psi.JSVariable;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.ecmal4.JSImportStatement;
import com.intellij.lang.javascript.psi.ecmal4.JSPackageStatement;
import com.intellij.lang.javascript.psi.ecmal4.XmlBackedJSClass;
import com.intellij.lang.javascript.psi.ecmal4.XmlBackedJSClassFactory;
import com.intellij.lang.javascript.psi.impl.JSChangeUtil;
import com.intellij.lang.javascript.psi.impl.JSParameterImpl;
import com.intellij.lang.javascript.psi.impl.JSPsiImplUtils;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.JSGenericTypesEvaluator;
import com.intellij.lang.javascript.psi.resolve.JSImportHandlingUtil;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.lang.javascript.psi.types.JSAnyType;
import com.intellij.lang.javascript.psi.types.JSArrayType;
import com.intellij.lang.javascript.psi.types.JSCodeBasedType;
import com.intellij.lang.javascript.psi.types.JSCompositeTypeFactory;
import com.intellij.lang.javascript.psi.types.JSGenericTypeImpl;
import com.intellij.lang.javascript.psi.types.JSNamedType;
import com.intellij.lang.javascript.psi.types.JSTypeImpl;
import com.intellij.lang.javascript.psi.types.JSUnionOrIntersectionType;
import com.intellij.lang.javascript.psi.types.JSUnionType;
import com.intellij.lang.javascript.psi.types.evaluable.JSClassExpressionType;
import com.intellij.lang.javascript.psi.types.guard.JSTypeGuardUtil;
import com.intellij.lang.javascript.psi.types.primitives.JSPrimitiveType;
import com.intellij.lang.javascript.psi.types.primitives.JSVoidType;
import com.intellij.lang.javascript.psi.util.JSClassUtils;
import com.intellij.lang.javascript.psi.util.JSProjectUtil;
import com.intellij.lang.javascript.psi.util.JSStubBasedPsiTreeUtil;
import com.intellij.lang.javascript.psi.util.JSUtils;
import com.intellij.openapi.application.WriteAction;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Pair;
import com.intellij.openapi.util.TextRange;
import com.intellij.psi.PsiComment;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiWhiteSpace;
import com.intellij.psi.impl.source.html.HtmlFileImpl;
import com.intellij.psi.impl.source.tree.injected.InjectedLanguageEditorUtil;
import com.intellij.psi.impl.source.xml.XmlTextImpl;
import com.intellij.psi.tree.IElementType;
import com.intellij.psi.tree.TokenSet;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.psi.util.PsiUtilCore;
import com.intellij.psi.xml.XmlAttribute;
import com.intellij.psi.xml.XmlAttributeValue;
import com.intellij.psi.xml.XmlFile;
import com.intellij.psi.xml.XmlTag;
import com.intellij.psi.xml.XmlText;
import com.intellij.psi.xml.XmlToken;
import com.intellij.psi.xml.XmlTokenType;
import com.intellij.util.Function;
import com.intellij.util.ObjectUtils;
import com.intellij.util.containers.ContainerUtil;
import com.intellij.xml.XmlElementDescriptor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;

import static com.intellij.lang.javascript.psi.impl.JSChangeUtil.findInsertionPlaceStartingFrom;

/**
 * The base of the ActionScript create-from-usage fixes. It puts the new declaration into the class, the MXML script or the file,
 * and starts a template for it.
 */
public abstract class ActionScriptBaseCreateFix extends FixAndIntentionAction implements HighPriorityAction {
  private static final String SCRIPT_TAG_NAME = "Script";
  private static final TokenSet LBRACE_LIKE_TOKENS = TokenSet.create(JSTokenTypes.LBRACE, JSTokenTypes.LBRACE_OR);
  private static final Function<PsiElement, Boolean> ourFilter = psiElement -> toSkipElement(psiElement);
  private static final Function<PsiElement, Boolean> ourObjectLiteralFieldLikeFilter = psiElement ->
    psiElement instanceof PsiComment
    || psiElement.getNode().getElementType() == JSTokenTypes.COMMA
    || psiElement instanceof JSProperty && ((JSProperty)psiElement).tryGetFunctionInitializer() == null;

  private int uniqueCounter;

  @Override
  protected void applyFix(Project project, PsiElement psiElement, @NotNull PsiFile file, @Nullable Editor editor) {
    doApplyFix(project, psiElement, file, editor);
  }

  protected final void doApplyFix(Project project, PsiElement psiElement, PsiFile file, Editor editor) {
    JSTypeEvaluationLocationProvider.withTypeEvaluationLocation(
      file, () -> doApplyFix(project, psiElement, file, editor, null, null));
  }

  @Override
  public boolean startInWriteAction() {
    return false;
  }

  protected final void doApplyFix(Project project,
                                  @NotNull PsiElement psiElement,
                                  @NotNull PsiFile file,
                                  @Nullable Editor editor,
                                  @Nullable PsiElement predefinedAnchor,
                                  @Nullable PsiElement predefinedScope) {
    Pair<@Nullable JSReferenceExpression, @Nullable PsiElement> anchor = calculateAnchors(psiElement);
    JSReferenceExpression referenceExpression = anchor.first;
    PsiElement nodeForAnchor = anchor.second;

    PsiFile realFile = file;

    if (file.getContext() != null) {
      realFile = InjectedLanguageManager.getInstance(project).getTopLevelFile(file);
      editor = editor == null ? null : InjectedLanguageEditorUtil.getTopLevelEditor(editor);
    }

    final JSExpression qualifier = referenceExpression == null ? null : referenceExpression.getQualifier();

    if (qualifier != null || psiElement instanceof XmlAttribute) {
      PsiElement type;
      if (psiElement instanceof XmlAttribute) {
        final XmlTag tag = (XmlTag)psiElement.getParent();
        final XmlElementDescriptor descriptor = tag.getDescriptor();
        type = descriptor == null ? null : descriptor.getDeclaration();
      }
      else {
        type = getScope(qualifier, file);
      }

      if (type == null) return; // can not resolve

      if (type instanceof XmlBackedJSClass) type = type.getParent().getContainingFile();
      // the editor shows the file of the fix, not the file of the template
      editor = null;

      if (type instanceof JSClass || type instanceof JSObjectLiteralExpression) {
        file = type.getContainingFile();
        realFile = file;
        predefinedScope = type;
        predefinedAnchor = findInsertionAnchorForScope(type, isIntroducingVariable());
      }
      else if (type instanceof JSFile) {
        file = (JSFile)type;
        realFile = file;
        predefinedAnchor = null;
        nodeForAnchor = file;
        predefinedScope = file;
      }
      else if (type instanceof XmlFile) {
        file = type.getContainingFile();
        realFile = file;
        predefinedAnchor = type;
      }
    }

    if (!FileModificationService.getInstance().prepareFileForWrite(realFile)) return;
    if (editor == null) editor = BaseCreateFix.getEditor(project, realFile);
    if (editor == null) return;

    final boolean isClassMember = psiElement instanceof XmlAttribute ||
                                  produceDeclarationInScope(predefinedAnchor == null ? psiElement : predefinedAnchor);
    PsiElement initialAnchor = calculateInitialAnchor(predefinedAnchor, nodeForAnchor);

    if (initialAnchor == null) return;

    PsiElement scope = getInsertionScope(predefinedScope, initialAnchor, isClassMember, skipParentIfClass());
    initialAnchor = PsiTreeUtil.findFirstParent(initialAnchor, el -> el.getParent() == scope || el == scope);

    final InsertPlaceInfo insertPlaceInfo = new InsertPlaceInfo(initialAnchor, realFile, isClassMember, isIntroducingVariable());

    if (insertPlaceInfo.anchor != null) {
      boolean isStatic = isStatic(psiElement, qualifier);

      referenceExpression = beforeStartTemplateAction(referenceExpression, editor, insertPlaceInfo.anchor, isStatic);
      final TemplateManager templateManager = TemplateManager.getInstance(project);
      Template template = templateManager.createTemplate("", "");
      template.setToReformat(true);

      if (insertPlaceInfo.addNewLineBefore) template.addTextSegment("\n");

      PsiElement anchorParent = ObjectUtils.coalesce(scope, insertPlaceInfo.anchor);
      PsiUtilCore.ensureValid(anchorParent);
      buildTemplate(template, referenceExpression, isStatic, anchorParent);

      if (insertPlaceInfo.toInsertNewLineAfter) template.addTextSegment("\n");

      int offset = calculateOffset(file, realFile, insertPlaceInfo);
      BaseCreateFix.navigate(project, editor, offset, realFile.getVirtualFile());
      templateManager.startTemplate(editor, template);
    }
  }

  protected @Nullable PsiElement calculateInitialAnchor(@Nullable PsiElement predefinedAnchor, @Nullable PsiElement nodeForAnchor) {
    return ObjectUtils.coalesce(predefinedAnchor,
                                JSUtils.findStatementAnchor(nodeForAnchor),
                                nodeForAnchor);
  }

  protected boolean skipParentIfClass() {
    return true;
  }

  private static @Nullable PsiElement getInsertionScope(@Nullable PsiElement predefinedScope,
                                                        @NotNull PsiElement initialAnchor,
                                                        boolean isFieldLevel,
                                                        boolean skipParentIfClass) {
    if (predefinedScope != null) {
      return predefinedScope;
    }
    if (isFieldLevel) {
      return PsiTreeUtil.getParentOfType(initialAnchor, JSClass.class, JSFile.class);
    }
    PsiElement parent = initialAnchor.getParent();
    return skipParentIfClass && parent instanceof JSClass ? parent.getParent() : parent;
  }

  protected @Nullable JSReferenceExpression beforeStartTemplateAction(@Nullable JSReferenceExpression referenceExpression,
                                                                      @NotNull Editor editor,
                                                                      @NotNull PsiElement anchor,
                                                                      boolean isStaticContext) {
    return referenceExpression;
  }

  private static boolean isStatic(PsiElement psiElement, JSExpression qualifier) {
    if (qualifier != null) {
      if (qualifier instanceof JSReferenceExpression) {
        PsiElement qualifierResolve = ((JSReferenceExpression)qualifier).resolve();
        PsiElement target = qualifierResolve != null ? JSStubBasedPsiTreeUtil.calculateMeaningfulElement(qualifierResolve) : null;
        return target instanceof JSClass || target instanceof XmlFile;
      }
      return false;
    }
    return JSResolveUtil.calculateStaticFromContext(psiElement);
  }

  private static int calculateOffset(PsiFile file, PsiFile realFile, InsertPlaceInfo insertPlaceInfo) {
    final TextRange anchorRange = insertPlaceInfo.anchor.getTextRange();
    int offset = insertPlaceInfo.insertAtEnd ? anchorRange.getEndOffset() : anchorRange.getStartOffset();

    if (file != realFile || file instanceof XmlFile) {
      final PsiFile anchorContainingFile = insertPlaceInfo.anchor.getContainingFile();
      final PsiElement anchorFileContext = anchorContainingFile.getContext();

      if (anchorFileContext != null) {
        if (anchorFileContext instanceof XmlText) {
          if (insertPlaceInfo.cdataStartOffset != 0) {
            offset += insertPlaceInfo.cdataStartOffset;
          }
          else {
            int cdataOffset = 0;
            if (anchorFileContext instanceof XmlTextImpl containingText && anchorFileContext.getText().contains("<![CDATA[")) {
              cdataOffset = containingText.getCDATAInterior().getStartOffset() - "<![CDATA[".length();
            }
            offset += ((XmlText)anchorFileContext).displayToPhysical(cdataOffset);
          }
        }
        offset += anchorFileContext.getTextOffset();
      }
      else if (insertPlaceInfo.cdataStartOffset != 0) {
        offset = insertPlaceInfo.cdataStartOffset;
      }
    }

    return offset;
  }

  protected boolean produceDeclarationInScope(PsiElement element) {
    JSElement scope = PsiTreeUtil.getParentOfType(element, JSPackageStatement.class, JSClass.class, JSObjectLiteralExpression.class);
    return !(scope instanceof JSPackageStatement);
  }

  protected @NotNull Pair<@Nullable JSReferenceExpression, @Nullable PsiElement> calculateAnchors(@NotNull PsiElement psiElement) {
    final JSReferenceExpression expression = PsiTreeUtil.getNonStrictParentOfType(psiElement, JSReferenceExpression.class);
    return new Pair<>(expression, expression);
  }

  /**
   * The place of the new declaration: the anchor and the line breaks around it.
   */
  public static class InsertPlaceInfo {
    public PsiElement anchor;
    public boolean insertAtEnd;
    public boolean toInsertNewLineAfter;
    public boolean addNewLineBefore;
    public int cdataStartOffset;

    public InsertPlaceInfo(PsiElement initialAnchor, PsiFile file, boolean isMember, boolean isFieldNotMethod) {
      anchor = initialAnchor;
      if (anchor != null && isMember) {
        PsiElement anchorParent = anchor.getParent();
        XmlFile contextFile = null;
        if (anchorParent instanceof JSFile && anchorParent.getContext() != null) {
          final PsiElement context = anchorParent.getContext();
          if (context instanceof XmlAttributeValue ||
              context instanceof XmlText && !SCRIPT_TAG_NAME.equals(((XmlTag)context.getParent()).getLocalName())
          ) {
            contextFile = (XmlFile)context.getContainingFile();
          }
        }
        else if (file instanceof XmlFile && !(file instanceof HtmlFileImpl)) {
          contextFile = (XmlFile)file;
        }

        if (contextFile != null) {
          final XmlTag rootTag = contextFile.getDocument().getRootTag();
          JSClass jsClass = XmlBackedJSClassFactory.getInstance().getXmlBackedClass(rootTag);
          JSFile jsFile = ((XmlBackedJSClassImpl)jsClass).findFirstScriptTag();

          if (jsFile != null) {
            anchor = isFieldNotMethod ? findInsertionPlaceStartingFrom(jsFile.getFirstChild(), true, ourFilter) : jsFile.getLastChild();
          }
          else {
            anchor = WriteAction.compute(() -> PsiTreeUtil.firstChild(((XmlBackedJSClassImpl)jsClass).createScriptTag().getContext()));
            insertAtEnd = true;
          }
        }
        else {
          if (anchorParent instanceof JSClass
              || anchorParent instanceof JSObjectLiteralExpression
              || anchorParent instanceof JSFile && anchorParent.getContext() != null) {
            if (isFieldNotMethod) {
              anchor = findInsertionPlaceBackward(anchor);
            }
            else {
              insertAtEnd = true;
            }
          }
        }
      }

      toInsertNewLineAfter = !insertAtEnd;
      if (!toInsertNewLineAfter) {
        PsiElement nextLeaf = PsiTreeUtil.nextLeaf(anchor);
        if (nextLeaf != null &&
            nextLeaf.getNode() != null &&
            nextLeaf.getNode().getElementType() == XmlTokenType.XML_CDATA_START) {
          cdataStartOffset += nextLeaf.getTextRange().getEndOffset() + 1;
        }
        if (doesNotContainNewline(nextLeaf)) {
          toInsertNewLineAfter = true;
        }
      }
      else if (!doesNotContainNewline(anchor)) {
        toInsertNewLineAfter = false;
      }

      if (!insertAtEnd &&
          anchor instanceof PsiWhiteSpace &&
          anchor.textToCharArray()[0] == '\n') {
        addNewLineBefore = true;
        toInsertNewLineAfter = false;
      }

      if (!insertAtEnd && anchor instanceof PsiWhiteSpace) {
        int at;

        if ((at = anchor.getText().indexOf("<![CDATA[")) != -1) {
          cdataStartOffset += at + "<!CDATA[".length() + 1;
          addNewLineBefore = true;
        }
        else if (anchor.getPrevSibling() == null &&
                 anchor.getContainingFile().getContext() != null) {
          addNewLineBefore = true;
        }
      }

      if (insertAtEnd &&
          anchor instanceof XmlToken &&
          ((XmlToken)anchor).getTokenType() == XmlTokenType.XML_CDATA_START) {
        addNewLineBefore = true;
      }

      if (isMember) {
        if (anchor instanceof PsiWhiteSpace && doesNotContainNewline(anchor)) {
          PsiElement prevSibling = anchor.getPrevSibling();
          if (prevSibling != null && !(prevSibling instanceof PsiWhiteSpace)) {
            addNewLineBefore = true;
          }
        }
        else if (insertAtEnd && (anchor instanceof JSVarStatement || anchor instanceof JSField)) {
          addNewLineBefore = true;
        }
      }
    }
  }

  protected static PsiElement findInsertionAnchorForScope(PsiElement jsClass, boolean isFieldOrVariable) {
    if (isFieldOrVariable) {
      ASTNode node = jsClass.getNode().findChildByType(LBRACE_LIKE_TOKENS);
      if (node != null) {
        ASTNode next = node.getTreeNext();
        if (next != null) {
          PsiElement candidate = findInsertionPlaceStartingFrom(next.getPsi(), false,
                                                                jsClass instanceof JSObjectLiteralExpression
                                                                ? ourObjectLiteralFieldLikeFilter
                                                                : ourFilter);
          if (candidate != null) {
            return candidate;
          }
        }
      }
    }
    return jsClass.getLastChild().getPrevSibling();
  }

  private static boolean doesNotContainNewline(PsiElement nextLeaf) {
    return !(nextLeaf instanceof PsiWhiteSpace) && !(nextLeaf instanceof XmlToken) || nextLeaf.getText().indexOf('\n') == -1;
  }

  protected boolean isIntroducingVariable() {
    return false;
  }

  private static PsiElement findInsertionPlaceBackward(PsiElement anchor) {
    while (true) {
      PsiElement anchorPrevSibling = anchor.getPrevSibling();
      ASTNode node;
      if (anchorPrevSibling == null ||
          anchorPrevSibling instanceof JSVarStatement ||
          anchorPrevSibling instanceof JSImportStatement ||
          anchorPrevSibling instanceof JSProperty ||
          anchor instanceof PsiWhiteSpace && anchor.getText().contains("\n") && anchorPrevSibling instanceof PsiComment ||
          (node = anchorPrevSibling.getNode()) != null
          && (LBRACE_LIKE_TOKENS.contains(node.getElementType()) || node.getElementType() == JSTokenTypes.COMMA)
      ) {
        break;
      }
      anchor = anchorPrevSibling;
    }
    return anchor;
  }

  private static boolean toSkipElement(PsiElement nextSibling) {
    return nextSibling instanceof PsiComment ||
           nextSibling instanceof JSImportStatement ||
           nextSibling instanceof JSVarStatement;
  }

  protected abstract void buildTemplate(final Template template,
                                        @Nullable JSReferenceExpression referenceExpression,
                                        boolean staticContext,
                                        @NotNull PsiElement anchorParent);

  public static PsiElement getScope(final JSExpression qualifier, final PsiFile file) {
    if (qualifier instanceof JSThisExpression) {
      PsiElement result = ((JSThisExpression)qualifier).resolve();
      if (result instanceof JSClass) {
        return result;
      }
      else if (result instanceof JSInitializerOwner) {
        result = ((JSInitializerOwner)result).getInitializer();
      }
      if (result instanceof JSObjectLiteralExpression) {
        return result;
      }
    }

    JSType type = JSResolveUtil.getExpressionJSType(qualifier);
    PsiElement source = getAcceptableSource(type);

    type = JSTypeUtils.getValuableType(type, qualifier);
    if (type instanceof JSGenericTypeImpl) {
      type = ((JSGenericTypeImpl)type).getType();
    }
    type = JSTypeUtils.unwrapType(type);
    if (source == null) {
      source = getAcceptableSource(type);
    }

    if (type != null && !isAcceptableScope(source)) {
      source = ActionScriptResolveUtil.findClassFromNamespace(type.getResolvedTypeText(), file);
    }

    if (type instanceof JSRecordType) {
      PsiElement sourceElement = type.getSourceElement();
      if (isAcceptableScope(sourceElement)) {
        return sourceElement;
      }
    }

    return source;
  }

  private static @Nullable PsiElement getAcceptableSource(@Nullable JSType type) {
    if (type == null) return null;
    PsiElement typeSource = type.getSourceElement();
    if ((type instanceof JSClassExpressionType ||
         type instanceof JSTypeImpl ||
         type instanceof JSCodeBasedType)
        && isAcceptableScope(typeSource)) {
      return typeSource;
    }
    return null;
  }

  private static boolean isAcceptableScope(@Nullable PsiElement sourceElement) {
    return sourceElement instanceof JSClass ||
           sourceElement instanceof JSObjectLiteralExpression ||
           sourceElement instanceof XmlFile ||
           sourceElement instanceof JSFile;
  }

  protected void addAccessModifier(final Template template,
                                   final @NotNull JSReferenceExpression referenceExpression,
                                   boolean staticContext,
                                   @NotNull JSClass targetClass) {
    boolean isConstructor = referenceExpression.getParent() instanceof JSNewExpression;
    JSClass classOfContextRef = ActionScriptResolveUtil.getClassOfContext(referenceExpression);
    if (!isConstructor && targetClass.isEquivalentTo(classOfContextRef)) {
      template.addTextSegment("private ");
    }
    else if (!targetClass.isInterface()) {
      JSAttributeList attributeList = targetClass.getAttributeList();
      if (attributeList != null && attributeList.getAccessType() == JSAttributeList.AccessType.PUBLIC ||
          classOfContextRef != null &&
          JSPsiImplUtils.differentPackageName(
            ActionScriptResolveUtil.getPackageName(targetClass),
            ActionScriptResolveUtil.getPackageName(classOfContextRef)
          )) {
        template.addTextSegment("public ");
      }
      else {
        template.addTextSegment("internal ");
      }
    }

    if (staticContext) {
      template.addTextSegment("static ");
    }
  }

  protected void addCompletionVar(final Template template) {
    final Expression paramTypeExpr = new MacroCallNode(MacroFactory.createMacro("complete"));
    template.addVariable("__Type" + uniqueCounter++, paramTypeExpr, paramTypeExpr, true);
  }

  protected void addSemicolonSegment(final Template template, final PsiElement context) {
    final String semicolon = JSCodeStyleSettings.getSemicolon(context);
    if (!semicolon.isEmpty()) template.addTextSegment(semicolon);
  }

  public static void addTypeVariable(Template template, String var, PsiElement context, String typeName) {
    // the import changes only an ActionScript file
    String type = context != null && !ActionScriptDialectDetector.isActionScript(context)
                  ? typeName
                  : WriteAction.compute(() -> ImportUtils.importAndShortenReference(typeName, context, true, true).first);
    Expression paramTypeExpr = new ConstantNode(type);
    template.addVariable(var + "Type", paramTypeExpr, paramTypeExpr, true);
  }

  protected void guessTypeAndAddTemplateVariable(Template template,
                                                 JSExpression referenceExpression,
                                                 PsiElement context,
                                                 boolean voidAllowed) {
    List<String> types = guessTypesForExpression(referenceExpression, context, voidAllowed);

    if (types.isEmpty()) {
      addCompletionVar(template);
    }
    else {
      Expression expression = types.size() == 1
                              ? new ConstantNode(types.get(0))
                              : new ConstantNode((Result)null).withLookupStrings(types);
      template.addVariable("__type" + referenceExpression.getText(), expression, expression, true);
    }
  }

  public static @Nullable String guessTypeForExpression(JSExpression referenceExpression, PsiElement context, boolean voidAllowed) {
    List<String> result = guessTypesForExpression(referenceExpression, context, voidAllowed);
    return result.size() == 1 ? result.get(0) : null;
  }

  public static @NotNull List<String> guessTypesForExpression(JSExpression referenceExpression, PsiElement context, boolean voidAllowed) {
    PsiElement parent = referenceExpression.getParent();

    boolean isCall = false;

    if (parent instanceof JSCallExpression) {
      isCall = true;
      parent = parent.getParent();
    }

    List<String> types = null;
    String type = null;
    JSExpression elementForWhichExprTypeToEvaluate = null;
    if (parent instanceof JSDefinitionExpression) {
      PsiElement grandParent = parent.getParent();

      if (grandParent instanceof JSAssignmentExpression) {
        elementForWhichExprTypeToEvaluate = ((JSAssignmentExpression)grandParent).getROperand();
      }
    }
    else if (parent instanceof JSReturnStatement) {
      final JSFunction fun = PsiTreeUtil.getParentOfType(referenceExpression, JSFunction.class);

      if (fun != null) {
        JSType returnType = fun.getReturnType();
        if (isNamedType(returnType) && !(returnType instanceof JSPrimitiveType)) {
          type =
            JSImportHandlingUtil.resolveTypeName(JSTypeUtils.getTypeMatchingNamespace(fun.getProject(), returnType.getTypeText()), fun);
        }
        else {
          type = returnType == null ? null : returnType.getTypeText(JSType.TypeTextFormat.CODE);
        }
      }
    }
    else if (parent instanceof JSExpressionStatement && voidAllowed) {
      type = "void";
    }
    else if (parent instanceof JSVariable variable) {
      types = getPossibleTypesText(parent, variable.getJSType());
    }
    else if (parent instanceof JSArgumentList) {
      JSExpression argument = isCall ? (JSExpression)referenceExpression.getParent() : referenceExpression;
      JSParameterItem parameter = ActionScriptResolveUtil.findParameterForUsedArgument(argument, (JSArgumentList)parent);
      if (parameter instanceof JSParameter jsParameter && !parameter.isRest()) {
        JSType declaredParameterType = jsParameter.getJSType();
        JSType parameterType = JSGenericTypesEvaluator.getEvaluator(referenceExpression).evaluateGenerics(
          declaredParameterType, ((JSCallExpression)parent.getParent()).getMethodExpression(),
          jsParameter.getDeclaringFunction()
        );
        if (parameterType == null) parameterType = declaredParameterType;
        types = getPossibleTypesText(jsParameter, parameterType);
      }
    }
    else if (parent instanceof JSAssignmentExpression) {
      JSExpression lOperand = ((JSAssignmentExpression)parent).getLOperand();
      if (lOperand != null) {
        JSType jsType = JSResolveUtil.getExpressionJSType(lOperand);
        type = jsType == null ? null : getTypeText(jsType, context);
      }
    }
    else if (parent instanceof JSPrefixExpression prefixExpr && isPlusPlusOrMinusMinusOperation(prefixExpr) ||
             parent instanceof JSPostfixExpression postfixExpr && isPlusPlusOrMinusMinusOperation(postfixExpr)) {
      type = JSCommonTypeNames.INT_TYPE_NAME;
    }
    else if (parent instanceof JSBinaryExpression binOp) {
      if (binOp.getLOperand() == referenceExpression) {
        elementForWhichExprTypeToEvaluate = binOp.getROperand();
      }
      else {
        elementForWhichExprTypeToEvaluate = binOp.getLOperand();
      }
    }
    else if (referenceExpression instanceof JSReferenceExpression || parent instanceof JSProperty) {
      JSType expectedType = JSDialectSpecificHandlersFactory.findExpectedType(
        referenceExpression.getParent() instanceof JSExpression parentExpression
        ? parentExpression : referenceExpression
      );
      if (expectedType != null && (voidAllowed || !(expectedType instanceof JSVoidType))) {
        type = getTypeText(expectedType, context);
      }
      else {
        elementForWhichExprTypeToEvaluate = referenceExpression;
      }
    }

    if (elementForWhichExprTypeToEvaluate != null) {
      JSType jsType = JSResolveUtil.getExpressionJSType(elementForWhichExprTypeToEvaluate);
      if (jsType == null) jsType = JSAnyType.get(elementForWhichExprTypeToEvaluate);
      type = getTypeText(JSTypeGuardUtil.getBaseTypeOfLiteralType(jsType), context);
    }

    if (type != null && type.equals("*")) {
      type = null;
    }

    if (type != null) {
      if (type.endsWith("[]")) {
        type = JSCommonTypeNames.ARRAY_CLASS_NAME;
      }
      else {
        type = ImportUtils.importAndShortenReference(type, referenceExpression, true, true).first;
      }
    }

    return types != null ? types : ContainerUtil.createMaybeSingletonList(type);
  }

  private static boolean isPlusPlusOrMinusMinusOperation(JSExpressionWithOperationNode expression) {
    IElementType sign = expression.getOperationSign();
    return sign == JSTokenTypes.PLUSPLUS || sign == JSTokenTypes.MINUSMINUS;
  }

  private static @NotNull List<String> getPossibleTypesText(@NotNull PsiElement context, JSType variableType) {
    JSType optimized = JSCompositeTypeFactory.optimizeTypeIfComposite(
      variableType, JSUnionOrIntersectionType.OptimizedKind.OPTIMIZED_NO_RESOLVE);

    if (optimized instanceof JSUnionType) {
      List<JSType> types = ((JSUnionType)optimized).getTypes();
      List<JSType> nullOrUndefined = ContainerUtil.filter(types, JSTypeUtils::isNullOrUndefinedType);
      types = ContainerUtil.filter(types, t -> !JSTypeUtils.isNullOrUndefinedType(t) && isNamedType(t));
      var result = ContainerUtil.map(types, t ->
        getTypeText(context, JSCompositeTypeFactory.createUnionType(t.getSource(), ContainerUtil.prepend(nullOrUndefined, t))));
      return ContainerUtil.append(ContainerUtil.filter(result, t -> !t.equals("*")), getTypeText(context, optimized));
    }
    else if (isNamedType(variableType)) {
      return ContainerUtil.createMaybeSingletonList(getTypeText(context, variableType));
    }
    else {
      return Collections.emptyList();
    }
  }

  private static @Nullable String getTypeText(@NotNull PsiElement context, JSType variableType) {
    return JSImportHandlingUtil.resolveTypeName(variableType.getTypeText(), context);
  }

  private static boolean isNamedType(JSType variableType) {
    return variableType instanceof JSNamedType ||
           variableType instanceof JSGenericTypeImpl ||
           variableType instanceof JSArrayType;
  }

  protected static @Nullable PsiElement findClass(final PsiElement anchorParent) {
    if (anchorParent instanceof JSClass) return anchorParent;
    if (anchorParent instanceof JSFile) {
      return ActionScriptResolveUtil.getXmlBackedClass((JSFile)anchorParent);
    }
    return null;
  }

  @Override
  protected boolean isAvailable(Project project, PsiElement element, Editor editor, PsiFile file) {
    Pair<JSReferenceExpression, PsiElement> anchor = calculateAnchors(element);
    final JSExpression qualifier = anchor.first == null ? null : anchor.first.getQualifier();
    //always possible to create a variable or function in current file
    if (qualifier == null || qualifier instanceof JSThisExpression) {
      return true;
    }
    PsiElement scope = getScope(qualifier, file);
    return scope != null && !JSProjectUtil.isInLibrary(scope);
  }

  public static @NotNull String getTypeText(@NotNull JSType type, @Nullable PsiElement contextElement) {
    return BaseCreateFix.getTypeText(type, contextElement);
  }
}
