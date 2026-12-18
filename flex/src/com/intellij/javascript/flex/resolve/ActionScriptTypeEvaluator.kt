// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.javascript.flex.resolve

import com.intellij.lang.javascript.JSElementTypes
import com.intellij.lang.javascript.JSTokenTypes
import com.intellij.lang.javascript.evaluation.JSCodeBasedTypeFactory
import com.intellij.lang.javascript.flex.FlexSupportLoader
import com.intellij.lang.javascript.index.JSLocalTypeEvaluatorBase
import com.intellij.lang.javascript.index.JSSymbolUtil
import com.intellij.lang.javascript.psi.JSArrayLiteralExpression
import com.intellij.lang.javascript.psi.JSBinaryExpression
import com.intellij.lang.javascript.psi.JSCallExpression
import com.intellij.lang.javascript.psi.JSCommonTypeNames
import com.intellij.lang.javascript.psi.JSConditionalExpression
import com.intellij.lang.javascript.psi.JSConstStatusOwner
import com.intellij.lang.javascript.psi.JSDefinitionExpression
import com.intellij.lang.javascript.psi.JSEmptyExpression
import com.intellij.lang.javascript.psi.JSExpression
import com.intellij.lang.javascript.psi.JSFieldVariable
import com.intellij.lang.javascript.psi.JSForInStatement
import com.intellij.lang.javascript.psi.JSFunction
import com.intellij.lang.javascript.psi.JSFunctionExpression
import com.intellij.lang.javascript.psi.JSFunctionItem
import com.intellij.lang.javascript.psi.JSIndexedPropertyAccessExpression
import com.intellij.lang.javascript.psi.JSLiteralExpression
import com.intellij.lang.javascript.psi.JSLiteralExpressionKind
import com.intellij.lang.javascript.psi.JSNamedElement
import com.intellij.lang.javascript.psi.JSNewExpression
import com.intellij.lang.javascript.psi.JSObjectLiteralExpression
import com.intellij.lang.javascript.psi.JSParameter
import com.intellij.lang.javascript.psi.JSParenthesizedExpression
import com.intellij.lang.javascript.psi.JSPostfixExpression
import com.intellij.lang.javascript.psi.JSPrefixExpression
import com.intellij.lang.javascript.psi.JSReferenceExpression
import com.intellij.lang.javascript.psi.JSThisExpression
import com.intellij.lang.javascript.psi.JSType
import com.intellij.lang.javascript.psi.JSTypeUtils
import com.intellij.lang.javascript.psi.JSVariable
import com.intellij.lang.javascript.psi.ecmal4.JSClass
import com.intellij.lang.javascript.psi.ecmal4.JSPackage
import com.intellij.lang.javascript.psi.ecmal4.JSQualifiedNamedElement
import com.intellij.lang.javascript.psi.ecmal4.JSSuperExpression
import com.intellij.lang.javascript.psi.ecmal4.impl.ActionScriptClassImpl
import com.intellij.lang.javascript.psi.impl.JSFunctionImpl
import com.intellij.lang.javascript.psi.impl.JSLiteralExpressionImpl
import com.intellij.lang.javascript.psi.impl.JSOffsetBasedImplicitElement
import com.intellij.lang.javascript.psi.impl.JSPsiImplUtils
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil
import com.intellij.lang.javascript.psi.resolve.JSEvaluateContext
import com.intellij.lang.javascript.psi.resolve.JSImportHandlingUtil
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil
import com.intellij.lang.javascript.psi.resolve.JSTagContextBuilder
import com.intellij.lang.javascript.psi.resolve.complexity.JSEvaluationResultElement
import com.intellij.lang.javascript.psi.resolve.complexity.JSEvaluationTask
import com.intellij.lang.javascript.psi.resolve.complexity.JSEvaluationTasks
import com.intellij.lang.javascript.psi.stubs.JSImplicitElement
import com.intellij.lang.javascript.psi.types.JSAnyType
import com.intellij.lang.javascript.psi.types.JSArrayTypeImpl
import com.intellij.lang.javascript.psi.types.JSContext
import com.intellij.lang.javascript.psi.types.JSGenericTypeImpl
import com.intellij.lang.javascript.psi.types.JSNamedType
import com.intellij.lang.javascript.psi.types.JSNamedTypeFactory
import com.intellij.lang.javascript.psi.types.JSStringLiteralTypeImpl
import com.intellij.lang.javascript.psi.types.JSTypeContext
import com.intellij.lang.javascript.psi.types.JSTypeParser
import com.intellij.lang.javascript.psi.types.JSTypeSource
import com.intellij.lang.javascript.psi.types.JSTypeSourceFactory
import com.intellij.lang.javascript.psi.types.evaluable.JSCustomElementType
import com.intellij.lang.javascript.psi.types.evaluable.JSEvaluableOnlyType
import com.intellij.lang.javascript.psi.types.guard.TypeScriptTypeRelations
import com.intellij.lang.javascript.psi.types.primitives.JSNumberType
import com.intellij.lang.javascript.psi.types.primitives.JSObjectType
import com.intellij.lang.javascript.psi.types.primitives.JSPrimitiveArrayType
import com.intellij.lang.javascript.psi.types.primitives.JSStringType
import com.intellij.lang.javascript.psi.util.JSTreeUtil
import com.intellij.lang.javascript.psi.util.JSUtils
import com.intellij.psi.PsiElement
import com.intellij.psi.ResolveResult
import com.intellij.psi.impl.source.tree.TreeElement
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.psi.xml.XmlAttribute
import com.intellij.psi.xml.XmlTag
import com.intellij.psi.xml.XmlToken
import com.intellij.psi.xml.XmlTokenType

/**
 * Evaluates the type of an ActionScript element.
 *
 * The evaluator does not use [com.intellij.lang.javascript.psi.resolve.JSTypeEvaluator].
 * It gets the type of a subexpression from [JSResolveUtil.getElementJSType], which caches the type.
 */
internal class ActionScriptTypeEvaluator private constructor(private var context: JSEvaluateContext) {
  private val results = ArrayList<JSEvaluationResultElement>()

  companion object {
    private const val MAX_RESOLVE_RESULT_COUNT_TO_EVALUATE = 20
    private const val REPEATER_CLASS_FQN = "mx.core.Repeater"

    @JvmStatic
    fun evaluate(element: PsiElement, context: JSEvaluateContext): JSEvaluationTask {
      val evaluator = ActionScriptTypeEvaluator(context)
      evaluator.evaluateElement(element)
      return JSEvaluationTasks.fromList(evaluator.results)
    }

    /**
     * Returns the return type of the function.
     * A method of `Vector` gets the type argument from the qualifier of [place].
     */
    @JvmStatic
    fun getReturnType(function: JSFunctionItem, place: PsiElement?): JSType? {
      val returnType = JSFunctionImpl.evaluateReturnTypeFromHierarchy(function)
      if (returnType is JSAnyType && (function.name == "pop" || function.name == "shift")) {
        val parent = ActionScriptResolveUtil.findParent(function)
        val classType = (parent as? JSClass)?.jsType
        if (classType != null && JSTypeUtils.isActionScriptVectorType(classType) && place is JSReferenceExpression) {
          val qualifier = place.qualifier ?: return returnType
          val qualifierType = ActionScriptResolveUtil.getQualifiedExpressionType(qualifier, place.containingFile) ?: return returnType
          val signature = JSResolveUtil.extractGenericSignature(qualifierType) ?: return returnType
          return JSTypeParser.createType(function.project, signature.genericType, JSTypeSourceFactory.createTypeSource(place))
        }
      }
      else if (JSGenericTypeImpl.isGenericActionScriptVectorType(returnType) && place is JSExpression) {
        val qualifier = (place as? JSReferenceExpression)?.qualifier ?: return returnType
        val expressionToCheck = qualifier.context as? JSCallExpression ?: qualifier
        val expressionType = ActionScriptResolveUtil.getQualifiedExpressionType(expressionToCheck, place.containingFile)
        if (expressionType != null &&
            (expressionType == JSCommonTypeNames.VECTOR_CLASS_NAME || expressionType.startsWith(JSCommonTypeNames.VECTOR_CLASS_NAME + ".<"))) {
          return JSTypeParser.createType(function.project, expressionType, JSTypeSourceFactory.createTypeSource(place))
        }
      }
      return returnType
    }

    private fun getExpressionType(expression: JSExpression?): JSType? {
      return if (expression != null) JSResolveUtil.getElementJSType(expression) else null
    }

    private fun createNamedType(name: String, expression: PsiElement): JSType {
      return JSNamedTypeFactory.createType(name, JSTypeSourceFactory.createTypeSource(expression, true), JSContext.INSTANCE)
    }

    /**
     * Returns the type of a literal. The method does not resolve references.
     */
    private fun getConstantType(expression: JSExpression): JSType? {
      if (expression is JSEmptyExpression) {
        return createNamedType(JSCommonTypeNames.UNDEFINED_TYPE_NAME, expression)
      }
      if (expression is JSPrefixExpression) {
        val sign = expression.operationSign
        if (sign === JSTokenTypes.PLUS || sign === JSTokenTypes.MINUS) {
          val operandType = expression.expression?.let { getConstantType(it) }
          return operandType as? JSNumberType ?: createNamedType(JSCommonTypeNames.NUMBER_TYPE_NAME, expression)
        }
      }
      val firstChildType = expression.node.firstChildNode?.elementType
      if (firstChildType === JSTokenTypes.XML_START_TAG_START) {
        return createNamedType(JSCommonTypeNames.XML_CLASS_NAME, expression)
      }
      if (firstChildType === JSTokenTypes.XML_START_TAG_LIST) {
        return createNamedType(JSCommonTypeNames.XML_LIST_CLASS_NAME, expression)
      }
      if (expression !is JSLiteralExpression || JSSymbolUtil.isUndefinedExpression(expression)) return null

      return when (expression.getExpressionKind(false)) {
        JSLiteralExpressionKind.QUOTED,
        JSLiteralExpressionKind.TEMPLATE_NO_ARGS,
        JSLiteralExpressionKind.TEMPLATE_WITH_ARGS -> createStringType(expression)
        JSLiteralExpressionKind.REGEXP -> createNamedType(JSCommonTypeNames.REG_EXP_CLASS_NAME, expression)
        JSLiteralExpressionKind.TRUE,
        JSLiteralExpressionKind.FALSE -> createNamedType(JSCommonTypeNames.BOOLEAN_TYPE_NAME, expression)
        JSLiteralExpressionKind.NULL -> JSAnyType.get(expression)
        JSLiteralExpressionKind.OCT,
        JSLiteralExpressionKind.OCT_BIGINT,
        JSLiteralExpressionKind.OBSOLETE_OCT,
        JSLiteralExpressionKind.HEX,
        JSLiteralExpressionKind.HEX_BIGINT,
        JSLiteralExpressionKind.DEC,
        JSLiteralExpressionKind.DEC_BIGINT,
        JSLiteralExpressionKind.BIN,
        JSLiteralExpressionKind.BIN_BIGINT,
        JSLiteralExpressionKind.OTHER_NUMERIC -> {
          val typeName = if (expression.value is Long) JSCommonTypeNames.INT_TYPE_NAME else JSCommonTypeNames.NUMBER_TYPE_NAME
          createNamedType(typeName, expression)
        }
        JSLiteralExpressionKind.XML,
        JSLiteralExpressionKind.UNKNOWN -> null
      }
    }

    private fun createStringType(literal: JSLiteralExpression): JSType {
      val typeSource = JSTypeSourceFactory.createTypeSource(literal, true)
      if (literal.textLength > JSLiteralExpressionImpl.MAX_LITERAL_PROCESSING_SIZE) {
        return JSNamedTypeFactory.createStringPrimitiveType(typeSource)
      }
      val value = literal.stringValue ?: return createNamedType(JSCommonTypeNames.STRING_TYPE_NAME, literal)
      return JSStringLiteralTypeImpl(value, true, typeSource)
    }

    /**
     * Tells if the initializer gives the type of each reference to the variable.
     * Then the type is strict.
     */
    private fun isTypedByInitializer(variable: JSFieldVariable): Boolean {
      if (JSPsiImplUtils.getRightmostInitializer(variable) is JSFunctionExpression) return true
      if (variable is JSParameter) return true
      if (variable is JSConstStatusOwner && variable.isConst) return true
      if (variable !is JSVariable) return true
      return !JSTreeUtil.hasLocalReassignments(variable.node as TreeElement, variable.hasBlockScope())
    }

    private fun isInsideRepeaterTag(xmlTag: XmlTag): Boolean {
      var parent: PsiElement? = xmlTag.parent
      while (parent is XmlTag) {
        if (REPEATER_CLASS_FQN == JSTagContextBuilder(parent, "").typeName) return true
        parent = parent.parent
      }
      return false
    }
  }

  private inline fun withContext(newContext: JSEvaluateContext, action: () -> Unit) {
    val previousContext = context
    context = newContext
    try {
      action()
    }
    finally {
      context = previousContext
    }
  }

  private fun addType(type: JSType?) {
    if (type != null) results.add(JSEvaluationResultElement.fromType(type, context))
  }

  private fun addAdditionalType(type: JSType) {
    results.add(JSEvaluationResultElement.fromAdditionalType(type, context))
  }

  private fun addUnknown(element: PsiElement) {
    addType(JSAnyType.get(element))
  }

  private fun evaluateElement(element: PsiElement) {
    if (element is JSExpression && element !is JSDefinitionExpression) {
      evaluateExpression(element)
    }
    else {
      evaluateDeclaration(element, context.processedExpression)
    }
  }

  private fun evaluateExpression(expression: JSExpression) {
    when (expression) {
      is JSReferenceExpression -> evaluateReference(expression)
      is JSNewExpression -> evaluateNewExpression(expression)
      is JSCallExpression -> evaluateCall(expression)
      is JSPrefixExpression -> evaluatePrefixExpression(expression)
      is JSPostfixExpression -> evaluatePostfixExpression(expression)
      is JSBinaryExpression -> evaluateBinaryExpression(expression)
      is JSArrayLiteralExpression -> addType(getArrayLiteralType(expression))
      is JSIndexedPropertyAccessExpression -> addComponentTypes(expression, expression.qualifier)
      is JSObjectLiteralExpression -> addType(JSObjectType(JSTypeSourceFactory.createTypeSource(expression), JSTypeContext.UNKNOWN))
      is JSParenthesizedExpression -> addType(getExpressionType(expression.innerExpression))
      is JSThisExpression -> evaluateThisExpression(expression)
      is JSSuperExpression -> evaluateSuperExpression(expression)
      is JSFunctionExpression -> addType(JSNamedTypeFactory.createFunctionType(JSTypeSourceFactory.createTypeSource(expression)))
      is JSConditionalExpression -> evaluateConditionalExpression(expression)
      is JSDefinitionExpression -> expression.expression?.let { evaluateExpression(it) }
      else -> addType(getConstantType(expression) ?: JSAnyType.get(expression))
    }
  }

  private fun evaluateReference(reference: JSReferenceExpression) {
    if (reference.qualifier == null && "undefined" == reference.referenceName) {
      addType(JSNamedTypeFactory.createUndefinedType(JSTypeSourceFactory.createTypeSource(reference, true)))
      return
    }
    forEachResolveResult(reference) { evaluateDeclaration(it, reference) }
  }

  /**
   * Runs [action] for each resolve result of [reference] in the context of the reference.
   * If no result remains, the type is unknown.
   */
  private inline fun forEachResolveResult(reference: JSReferenceExpression, action: (PsiElement) -> Unit) {
    val resolveResults = reference.multiResolve(false)
    val resultsToProcess = if (resolveResults.size >= MAX_RESOLVE_RESULT_COUNT_TO_EVALUATE ||
                               resolveResults.size > 1 && resolveResults.none { it.isValidResult }) {
      ResolveResult.EMPTY_ARRAY
    }
    else {
      resolveResults
    }
    val isStrict = JSResolveUtil.isResolveStrict(reference, resolveResults)
    var referenceContext = context.withProcessedExpression(reference)
    if (!isStrict) referenceContext = referenceContext.withCombinedStrictness(false)
    withContext(referenceContext) {
      if (isStrict || resultsToProcess.size <= 1) {
        for (resolveResult in resultsToProcess) {
          resolveResult.element?.let(action)
        }
      }
      if (resultsToProcess.isEmpty()) addUnknown(reference)
    }
  }

  /**
   * Adds the type of a reference to [element].
   * The context gets [element] as its source, because the resolve of a qualified reference reads the source.
   * For example, a class as the source makes the qualifier static.
   */
  private fun evaluateDeclaration(element: PsiElement, reference: JSReferenceExpression?) {
    withContext(context.withSource(element)) {
      evaluateDeclarationWithSource(element, reference)
    }
  }

  private fun evaluateDeclarationWithSource(element: PsiElement, reference: JSReferenceExpression?) {
    var declaration = element
    if (declaration is JSOffsetBasedImplicitElement && FlexSupportLoader.isFlexMxmFile(declaration.containingFile)) {
      declaration = declaration.elementAtOffset ?: return
    }
    when {
      declaration is XmlToken -> evaluateMxmlToken(declaration)
      declaration is JSPackage -> addType(JSCustomElementType(declaration))
      declaration is JSFieldVariable -> evaluateVariable(declaration)
      declaration is JSImplicitElement -> addType(declaration.jsType)
      declaration is JSClass -> evaluateClass(declaration, reference)
      declaration is JSFunction && declaration.isConstructor && declaration.context is JSClass ->
        evaluateClass(declaration.context as JSClass, reference)
      declaration is JSDefinitionExpression -> addType(declaration.jsType ?: getExpressionType(declaration.initializer))
      declaration is JSFunction -> evaluateFunction(declaration, reference)
      declaration is JSNamedElement -> {
        val name = (declaration as? JSQualifiedNamedElement)?.qualifiedName ?: declaration.name ?: return
        addType(JSNamedTypeFactory.createType(name, JSTypeSourceFactory.createTypeSource(declaration, false), JSContext.STATIC))
      }
    }
  }

  private fun evaluateClass(jsClass: JSClass, reference: JSReferenceExpression?) {
    if (reference != null) addType(ActionScriptResolveUtil.getTypeFromClass(reference, jsClass))
  }

  private fun evaluateFunction(function: JSFunction, reference: JSReferenceExpression?) {
    when {
      function.isGetProperty -> addType(getReturnType(function, reference))
      function.isSetProperty -> addType(JSResolveUtil.getTypeFromSetAccessor(function))
      else -> addType(JSNamedTypeFactory.createFunctionType(JSTypeSourceFactory.createTypeSource(function)))
    }
  }

  private fun evaluateVariable(variable: JSFieldVariable) {
    var type = variable.jsType
    if (variable is JSParameter && variable.isRest) {
      val typeSource = if (type?.sourceElement != null) {
        type.source
      }
      else {
        JSTypeSourceFactory.createTypeSource(variable, variable.typeDecorator.isExplicitlyDeclared)
      }
      type = JSArrayTypeImpl(type, typeSource)
    }
    if (type != null) {
      addType(type)
      if (JSTypeUtils.isNewPropertiesDefinitionAllowed(type, false)) addNamespaceOfVariable(variable)
      return
    }

    val initializer = variable.initializer
    if (initializer != null) {
      // the lazy type keeps the initializer, so the completion can list the properties of an object literal
      withContext(context.withCombinedStrictness(isTypedByInitializer(variable))) {
        addType(JSCodeBasedTypeFactory.getPsiBasedType(initializer, context))
      }
    }
    else {
      val forInStatement = (variable as? JSVariable)?.let { ActionScriptResolveUtil.findParent(it) } as? JSForInStatement
      if (forInStatement != null && forInStatement.isForEach && PsiTreeUtil.isAncestor(forInStatement.varDeclaration, variable, true)) {
        addComponentTypes(null, forInStatement.collectionExpression)
      }
    }
    addNamespaceOfVariable(variable)
  }

  /**
   * Adds the namespace of a variable without a static type.
   * The members that the code assigns to the variable then resolve.
   */
  private fun addNamespaceOfVariable(variable: JSFieldVariable) {
    JSNamedTypeFactory.buildProvidedNamespace(variable, false)?.let { addAdditionalType(it) }
  }

  private fun evaluateMxmlToken(token: XmlToken) {
    val attribute = PsiTreeUtil.getParentOfType(token, XmlAttribute::class.java)
    val tag = PsiTreeUtil.getParentOfType(token, XmlTag::class.java)
    if (token.tokenType === XmlTokenType.XML_ATTRIBUTE_VALUE_TOKEN &&
        attribute != null &&
        "id" == attribute.name &&
        tag != null &&
        isInsideRepeaterTag(tag)) {
      if (ActionScriptClassResolver.findClassByQNameStatic(JSCommonTypeNames.ARRAY_CLASS_NAME, token) == null) return
      val itemTypeName = JSTagContextBuilder(token, null).typeName
      val source = JSTypeSourceFactory.createTypeSource(token)
      if (itemTypeName != null) {
        addType(JSArrayTypeImpl(JSNamedType.createType(itemTypeName, source, JSContext.INSTANCE), source))
      }
      else {
        addType(JSPrimitiveArrayType(source, JSTypeContext.INSTANCE))
      }
      return
    }
    val jsClass = JSResolveUtil.getClassFromTagNameInMxml(PsiTreeUtil.getParentOfType(token, XmlTag::class.java, false))
    val name = jsClass?.qualifiedName ?: return
    addType(JSNamedType.createType(name, JSTypeSourceFactory.createTypeSource(jsClass, false), JSContext.UNKNOWN))
  }

  private fun evaluateNewExpression(newExpression: JSNewExpression) {
    val methodExpression = newExpression.methodExpression ?: return
    if (methodExpression is JSArrayLiteralExpression) {
      // the vector literal: new <T>[...]
      val source = JSTypeSourceFactory.createTypeSource(methodExpression)
      var type: JSType = JSNamedType.createType(JSCommonTypeNames.VECTOR_CLASS_NAME, source, JSContext.INSTANCE)
      val itemType = newExpression.arrayInitializingType
      if (itemType != null) {
        val itemTypeName = JSImportHandlingUtil.resolveTypeName(itemType.text, newExpression)
        val itemJSType = JSTypeParser.createType(newExpression.project, itemTypeName, source) ?: JSAnyType.get(source)
        type = JSGenericTypeImpl(source, type, itemJSType)
      }
      addType(type)
      return
    }

    var type: JSType = JSAnyType.get(methodExpression)
    if (methodExpression is JSReferenceExpression) {
      var resolved = methodExpression.resolve()
      if (JSResolveUtil.isConstructorFunction(resolved) && resolved?.parent is JSClass) {
        resolved = resolved.parent
      }
      if (resolved is JSClass || resolved == null) {
        val typeFromText = JSTypeParser.createType(methodExpression.project, methodExpression.text,
                                                   JSTypeSourceFactory.createTypeSource(methodExpression))
        if (typeFromText != null) {
          if (resolved == null) {
            addAdditionalType(typeFromText)
          }
          else {
            type = typeFromText
          }
        }
      }
    }
    addType(type)
  }

  private fun evaluateCall(call: JSCallExpression) {
    var methodExpression = call.methodExpression ?: return
    if (methodExpression is JSReferenceExpression &&
        (methodExpression.referenceName == "apply" || methodExpression.referenceName == "call")) {
      methodExpression = getInvokedFunctionOfApplyOrCall(methodExpression)
    }
    val unparenthesized = JSUtils.unparenthesize(methodExpression)
    if (unparenthesized is JSFunctionExpression) {
      addType(getReturnType(unparenthesized, methodExpression) ?: JSAnyType.get(methodExpression))
      return
    }
    if (methodExpression !is JSReferenceExpression) {
      addType(getCallReturnType(getExpressionType(methodExpression), call, methodExpression))
      return
    }

    val resolved = methodExpression.resolve()
    if (resolved is ActionScriptClassImpl) {
      // a type cast: Foo(x)
      addType(ActionScriptResolveUtil.getTypeFromClass(methodExpression, resolved))
      return
    }

    forEachResolveResult(methodExpression) { element ->
      if (element is JSFunction) {
        var returnType = getReturnType(element, methodExpression)
        if (returnType != null && element.isGetProperty) {
          returnType = getCallReturnType(returnType, call, methodExpression)
        }
        addType(returnType ?: JSAnyType.get(methodExpression))
      }
      else {
        val declarationEvaluator = ActionScriptTypeEvaluator(context)
        declarationEvaluator.evaluateDeclaration(element, methodExpression)
        for (result in declarationEvaluator.results) {
          if (result.isAdditionalType) continue
          addType(getCallReturnType(result.type, call, methodExpression))
        }
      }
    }
  }

  /**
   * For `f.apply(...)` and `f.call(...)` of the predefined `Function` class, returns `f`.
   */
  private fun getInvokedFunctionOfApplyOrCall(methodExpression: JSReferenceExpression): JSExpression {
    val qualifier = methodExpression.qualifier ?: return methodExpression
    for (result in methodExpression.multiResolve(false)) {
      val function = result.element as? JSFunction ?: continue
      if ((function.parent as? JSClass)?.qualifiedName == JSCommonTypeNames.FUNCTION_TYPE_NAME) return qualifier
    }
    return methodExpression
  }

  private fun getCallReturnType(functionType: JSType?, call: JSCallExpression, methodExpression: JSExpression): JSType {
    var type = functionType ?: return JSAnyType.get(methodExpression)
    if (type is JSEvaluableOnlyType) type = type.substitute()
    return JSTypeUtils.getReturnType(type, call) ?: JSAnyType.get(methodExpression)
  }

  private fun evaluatePrefixExpression(expression: JSPrefixExpression) {
    val sign = expression.operationSign
    when {
      sign === JSTokenTypes.EXCL || sign === JSTokenTypes.DELETE_KEYWORD -> {
        addType(createNamedType(JSCommonTypeNames.BOOLEAN_TYPE_NAME, expression))
      }
      sign === JSTokenTypes.PLUS ||
      sign === JSTokenTypes.MINUS ||
      sign === JSTokenTypes.PLUSPLUS ||
      sign === JSTokenTypes.MINUSMINUS ||
      sign === JSTokenTypes.TILDE -> {
        if (JSSymbolUtil.isLiteralOrLiteralWithSign(expression)) {
          addType(getConstantType(expression) ?: JSAnyType.get(expression))
          return
        }
        val operandTypeText = getExpressionType(expression.expression)?.typeText
        if (operandTypeText != null) {
          addType(createNamedType(operandTypeText, expression))
        }
        else {
          addUnknown(expression)
        }
      }
      sign === JSTokenTypes.TYPEOF_KEYWORD -> addType(createNamedType(JSCommonTypeNames.STRING_TYPE_NAME, expression))
      else -> addUnknown(expression)
    }
  }

  private fun evaluatePostfixExpression(expression: JSPostfixExpression) {
    val sign = expression.operationSign
    if (sign === JSTokenTypes.PLUSPLUS || sign === JSTokenTypes.MINUSMINUS) {
      addType(getExpressionType(expression.expression) ?: JSAnyType.get(expression))
    }
  }

  private fun evaluateBinaryExpression(expression: JSBinaryExpression) {
    val lOperand = expression.lOperand ?: return
    val rOperand = expression.rOperand ?: return
    val sign = expression.operationSign
    when {
      sign === JSTokenTypes.AS_KEYWORD -> evaluateAsExpression(expression, rOperand)
      JSTokenTypes.BOOLEAN_RESULT_OPERATIONS.contains(sign) -> {
        addType(JSNamedTypeFactory.createBooleanPrimitiveType(JSTypeSourceFactory.createTypeSource(expression, true)))
      }
      sign === JSTokenTypes.DIV -> {
        addType(JSNamedTypeFactory.createNumberPrimitiveType(JSTypeSourceFactory.createTypeSource(expression, true)))
      }
      sign === JSTokenTypes.OROR || sign === JSTokenTypes.ANDAND -> {
        val lType = JSTypeUtils.getValuableType(getExpressionType(lOperand), lOperand)
        val rType = JSTypeUtils.getValuableType(getExpressionType(rOperand), rOperand)
        addType(lType)
        addType(rType)
        if (lType == null && rType == null) addUnknown(expression)
      }
      JSTokenTypes.ADDITIVE_OPERATIONS.contains(sign) ||
      JSTokenTypes.MULTIPLICATIVE_OPERATIONS.contains(sign) ||
      sign === JSTokenTypes.AND ||
      sign === JSTokenTypes.OR ||
      sign === JSTokenTypes.XOR -> {
        val rType = JSTypeUtils.getValuableType(getExpressionType(rOperand), rOperand)
        val lType = if (sign === JSTokenTypes.PLUS && rType is JSStringType) {
          null
        }
        else {
          JSTypeUtils.getValuableType(getExpressionType(lOperand), lOperand)
        }
        addType(JSLocalTypeEvaluatorBase.evaluatePlusForExpandedTypes(expression, lType, rType) ?: JSAnyType.get(expression))
      }
      JSElementTypes.ASSIGNMENT_OPERATIONS.contains(sign) -> {
        // the type of an assignment is the type of the left operand
        val leftExpression = if (lOperand is JSDefinitionExpression) lOperand.expression else lOperand
        addType(getExpressionType(leftExpression))
      }
      JSTokenTypes.SHIFT_OPERATIONS.contains(sign) -> addType(getExpressionType(lOperand) ?: JSAnyType.get(expression))
    }
  }

  private fun evaluateAsExpression(expression: JSBinaryExpression, typeExpression: JSExpression) {
    val typeOfVariable = ((typeExpression as? JSReferenceExpression)?.resolve() as? JSVariable)?.jsType
    if (typeOfVariable is JSNamedType && "Class" == typeOfVariable.getTypeText(JSType.TypeTextFormat.SIMPLE)) {
      // the class is known only at run time
      addUnknown(expression)
    }
    else {
      addType(JSTypeParser.createType(typeExpression.project, typeExpression.text, JSTypeSourceFactory.createTypeSource(typeExpression)))
    }
  }

  private fun evaluateThisExpression(expression: JSThisExpression) {
    val jsClass = expression.resolve() as? JSClass
    if (jsClass == null) {
      addUnknown(expression)
      return
    }
    val staticOrInstance = if (JSResolveUtil.calculateStaticFromContext(expression)) JSContext.STATIC else JSContext.INSTANCE
    val typeSource: JSTypeSource = JSTypeSourceFactory.createTypeSource(expression, true)
    val name = jsClass.qualifiedName
    addType(if (name != null) JSNamedTypeFactory.createType(name, typeSource, staticOrInstance) else JSAnyType.get(typeSource))
  }

  private fun evaluateSuperExpression(expression: JSSuperExpression) {
    val superClass = JSResolveUtil.getClassOfContext(expression)?.superClasses?.firstOrNull() ?: return
    val name = superClass.qualifiedName ?: return
    addType(JSNamedTypeFactory.createType(name, JSTypeSourceFactory.createTypeSource(superClass), JSContext.UNKNOWN))
  }

  private fun evaluateConditionalExpression(expression: JSConditionalExpression) {
    val thenType = expression.thenBranch?.let { getExpressionType(it) ?: JSAnyType.get(expression) }
    val elseType = expression.elseBranch?.let { getExpressionType(it) ?: JSAnyType.get(expression) }
    if (thenType != null || elseType != null) {
      addType(TypeScriptTypeRelations.getBestChoiceType(thenType, elseType, expression))
    }
  }

  private fun getArrayLiteralType(expression: JSArrayLiteralExpression): JSType {
    val typeSource = JSTypeSourceFactory.createTypeSource(expression, true)
    if (expression.isEmpty) return JSArrayTypeImpl(JSAnyType.get(expression), typeSource)
    val providers = expression.expressions.map { item ->
      JSTypeUtils.TypeProvider { getConstantType(item) ?: getExpressionType(item) }
    }
    return JSArrayTypeImpl(JSTypeUtils.getCommonType(providers, expression, true), typeSource)
  }

  /**
   * Adds the type of an item of the collection.
   */
  private fun addComponentTypes(expression: JSExpression?, collectionExpression: JSExpression?) {
    if (collectionExpression == null) return
    val collectionType = TypeScriptTypeRelations.expandAndOptimizeTypeRecursive(getExpressionType(collectionExpression),
                                                                               collectionExpression)
    val componentType = JSTypeUtils.getIndexableComponentType(collectionType, true, false)
    addType(componentType ?: JSAnyType.get(expression ?: collectionExpression))
  }
}
