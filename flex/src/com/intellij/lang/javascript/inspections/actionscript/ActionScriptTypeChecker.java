// Copyright 2000-2024 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.inspections.actionscript;

import com.intellij.codeInspection.LocalQuickFix;
import com.intellij.codeInspection.ProblemHighlightType;
import com.intellij.javascript.flex.mxml.FlexCommonTypeNames;
import com.intellij.javascript.flex.resolve.ActionScriptClassResolver;
import com.intellij.lang.javascript.DialectDetector;
import com.intellij.lang.javascript.DialectOptionHolder;
import com.intellij.lang.javascript.JSTokenTypes;
import com.intellij.lang.javascript.JavaScriptBundle;
import com.intellij.lang.javascript.flex.FlexBundle;
import com.intellij.lang.javascript.flex.completion.ActionScriptSmartCompletionContributor;
import com.intellij.lang.javascript.psi.JSArrayLiteralExpression;
import com.intellij.lang.javascript.psi.JSCallExpression;
import com.intellij.lang.javascript.psi.JSCommonTypeNames;
import com.intellij.lang.javascript.psi.JSExpression;
import com.intellij.lang.javascript.psi.JSForInStatement;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSFunctionExpression;
import com.intellij.lang.javascript.psi.JSLiteralExpression;
import com.intellij.lang.javascript.psi.JSNamedElement;
import com.intellij.lang.javascript.psi.JSNewExpression;
import com.intellij.lang.javascript.psi.JSParameter;
import com.intellij.lang.javascript.psi.JSParameterList;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.JSSpreadExpression;
import com.intellij.lang.javascript.psi.JSType;
import com.intellij.lang.javascript.psi.JSVarStatement;
import com.intellij.lang.javascript.psi.JSVariable;
import com.intellij.lang.javascript.psi.ecmal4.JSClass;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.JSInheritanceUtil;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.lang.javascript.psi.types.JSAnyType;
import com.intellij.lang.javascript.psi.types.JSContext;
import com.intellij.lang.javascript.psi.types.JSGenericTypeImpl;
import com.intellij.lang.javascript.psi.types.JSNamedType;
import com.intellij.lang.javascript.psi.types.JSTypeParser;
import com.intellij.lang.javascript.psi.types.JSTypeSourceFactory;
import com.intellij.lang.javascript.validation.JSProblemReporter;
import com.intellij.lang.javascript.validation.JSTypeChecker;
import com.intellij.lang.javascript.validation.ValidateTypesUtil;
import com.intellij.lang.javascript.validation.fixes.ActionScriptChangeTypeFix;
import com.intellij.lang.javascript.validation.fixes.ActionScriptCreateInheritanceFix;
import com.intellij.lang.javascript.validation.fixes.ActionScriptInsertCastFix;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.util.ProcessingContext;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.PropertyKey;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import static com.intellij.lang.javascript.psi.JSCommonTypeNames.ANY_TYPE;
import static com.intellij.lang.javascript.psi.JSCommonTypeNames.FUNCTION_CLASS_NAMES;
import static com.intellij.lang.javascript.psi.JSCommonTypeNames.OBJECT_CLASS_NAME;
import static com.intellij.lang.javascript.psi.JSCommonTypeNames.STRING_CLASS_NAME;
import static com.intellij.lang.javascript.validation.ValidateTypesUtil.getHighlightTypeForTypeOrSignatureProblem;

/**
 * @author Konstantin.Ulitin
 */
public class ActionScriptTypeChecker extends JSTypeChecker {

  public ActionScriptTypeChecker(JSProblemReporter<?> reporter) {
    super(withErrorAsDefaultLevel(reporter));
  }

  /**
   * Reports a type problem without an explicit highlight type as an error, because ActionScript is a statically typed language.
   */
  private static @NotNull JSProblemReporter<?> withErrorAsDefaultLevel(@NotNull JSProblemReporter<?> reporter) {
    return (place, rangeWithinElement, message, highlightType, fixes) ->
      reporter.registerProblem(place, rangeWithinElement, message,
                               highlightType != null ? highlightType : ProblemHighlightType.GENERIC_ERROR, fixes);
  }

  @Override
  protected @Nullable LocalQuickFix createInheritanceFix(@NotNull JSClass expectedClass, @NotNull JSClass actualClass) {
    return new ActionScriptCreateInheritanceFix(actualClass, expectedClass.getQualifiedName(), expectedClass.isInterface());
  }

  @Override
  public boolean checkExpressionIsAssignableToTypeAndReportError(JSExpression expr,
                                                                 @Nullable JSType jsType,
                                                                 @Nullable PsiElement typeOwner,
                                                                 @NotNull String problemKey,
                                                                 @Nullable ProcessingContext context,
                                                                 @Nullable JSType expressionJSType) {
    if (jsType == null || expressionJSType == null || skipByExpressionType(expr, expressionJSType)) return true;
    if (expressionJSType instanceof JSNamedType namedType && namedType.isStaticOrInstance() == JSContext.STATIC) return true;

    DialectOptionHolder holder = DialectDetector.dialectOfElement(expr);
    if (!isRawVectorAssignedToGenericVector(jsType, expressionJSType) && JSResolveUtil.isAssignableJSType(jsType, expressionJSType, context)) {
      if (!checkIfNullIsAssignedToNumeric(expr, jsType, expressionJSType)) return true;
      registerProblem(
        expr,
        JavaScriptBundle.message("javascript.expression.type.implicitly.coerced.to.unrelated.type",
                                 jsType.getTypeText(JSType.TypeTextFormat.PRESENTABLE),
                                 expressionJSType.getTypeText(JSType.TypeTextFormat.PRESENTABLE)),
        ProblemHighlightType.GENERIC_ERROR_OR_WARNING,
        getFixes(expr, jsType, typeOwner, expressionJSType, context, holder).toArray(LocalQuickFix.EMPTY_ARRAY)
      );
      return false;
    }
    if (isTargetOfDynamicType(expr)) return true;

    // the message has no details about the assignability: they describe the structural types of TypeScript
    registerProblem(
      expr,
      JavaScriptBundle.message(problemKey,
                               jsType.getTypeText(JSType.TypeTextFormat.PRESENTABLE),
                               expressionJSType.getTypeText(JSType.TypeTextFormat.PRESENTABLE)),
      ProblemHighlightType.GENERIC_ERROR,
      getFixes(expr, jsType, typeOwner, expressionJSType, context, holder).toArray(LocalQuickFix.EMPTY_ARRAY)
    );
    return false;
  }

  /**
   * {@code Vector} without a type parameter is not assignable to {@code Vector.<T>}. The JavaScript generic types accept it.
   */
  private static boolean isRawVectorAssignedToGenericVector(@NotNull JSType type, @NotNull JSType expressionType) {
    return type instanceof JSGenericTypeImpl genericType &&
           genericType.getArguments().size() == 1 &&
           JSNamedType.isNamedTypeWithName(genericType.getType(), JSCommonTypeNames.VECTOR_CLASS_NAME) &&
           JSNamedType.isNamedTypeWithName(expressionType, JSCommonTypeNames.VECTOR_CLASS_NAME);
  }

  static boolean checkIfNullIsAssignedToNumeric(JSExpression expr, JSType type, JSType expressionType) {
    return expressionType instanceof JSAnyType &&
           expr instanceof JSLiteralExpression &&
           expr.getFirstChild().getNode().getElementType() == JSTokenTypes.NULL_KEYWORD &&
           type instanceof JSNamedType &&
           (JSNamedType.isNamedTypeWithName(type, "Number") ||
            JSNamedType.isNamedTypeWithName(type, "int") ||
            JSNamedType.isNamedTypeWithName(type, "uint"));
  }

  /**
   * Returns true if the qualifier of the expression has the type XML, XMLList or a subclass of {@code flash.utils.Proxy}.
   * The members of these types are dynamic, so the checker does not report a type mismatch.
   */
  private static boolean isTargetOfDynamicType(@NotNull JSExpression expr) {
    JSExpression exprToCheckForProxy = expr;
    if (exprToCheckForProxy instanceof JSCallExpression callExpression) {
      exprToCheckForProxy = callExpression.getMethodExpression();
      if (expr instanceof JSNewExpression && exprToCheckForProxy instanceof JSArrayLiteralExpression) {
        exprToCheckForProxy = null;
      }
    }
    if (exprToCheckForProxy instanceof JSReferenceExpression referenceExpression) {
      exprToCheckForProxy = referenceExpression.getQualifier();
    }
    if (exprToCheckForProxy == null || exprToCheckForProxy instanceof JSLiteralExpression) return false;

    String typeOfImmediateTarget = ActionScriptResolveUtil.getQualifiedExpressionType(exprToCheckForProxy, expr.getContainingFile());
    if (typeOfImmediateTarget == null) return false;
    PsiElement typeOfTarget = JSResolveUtil.findType(typeOfImmediateTarget, exprToCheckForProxy, true);
    if (!(typeOfTarget instanceof JSClass targetClass)) return false;
    if (JSCommonTypeNames.XML_CLASS_NAME.equals(typeOfImmediateTarget) ||
        JSCommonTypeNames.XML_LIST_CLASS_NAME.equals(typeOfImmediateTarget)) {
      return true;
    }
    PsiElement proxyClass = ActionScriptClassResolver.findClassByQNameStatic(ActionScriptResolveUtil.FLASH_UTILS_PROXY, targetClass.getResolveScope());
    return proxyClass instanceof JSClass && JSInheritanceUtil.isParentClass(targetClass, (JSClass)proxyClass, false);
  }

  @Override
  protected @NotNull Collection<LocalQuickFix> getFixes(JSExpression expr,
                                                        @NotNull JSType declaredJSType,
                                                        @Nullable PsiElement elementToChangeTypeOf,
                                                        @NotNull JSType expressionJSType,
                                                        ProcessingContext context,
                                                        @Nullable DialectOptionHolder holder) {
    Collection<LocalQuickFix> fixes = super.getFixes(expr, declaredJSType, elementToChangeTypeOf, expressionJSType, context, holder);
    if (expr instanceof JSSpreadExpression) return fixes;
    List<LocalQuickFix> result = new ArrayList<>();
    result.add(createInsertCastFix(formatTypeForFix(declaredJSType, expr), expr));
    result.addAll(fixes);
    return result;
  }

  @Override
  protected @NotNull LocalQuickFix createInsertCastFix(String type, @NotNull JSExpression expression) {
    return LocalQuickFix.from(new ActionScriptInsertCastFix(type, expression));
  }

  @Override
  protected @NotNull LocalQuickFix createChangeTypeFix(@NotNull JSNamedElement element,
                                                       String typeText,
                                                       @PropertyKey(resourceBundle = JavaScriptBundle.BUNDLE) String nameKey) {
    return LocalQuickFix.from(new ActionScriptChangeTypeFix(element, typeText, nameKey));
  }

  @Override
  public boolean checkExpressionIsAssignableToVariable(JSVariable p,
                                                       final JSExpression expr,
                                                       @PropertyKey(resourceBundle = JavaScriptBundle.BUNDLE) String problemKey) {
    final JSType type = p.getJSType();
    boolean isAssignable =
      checkExpressionIsAssignableToTypeAndReportError(expr, type, p, problemKey, null, true);

    if (isAssignable &&
        type != null && FUNCTION_CLASS_NAMES.contains(type.getResolvedTypeText()) &&
        p instanceof JSParameter &&
        isAddEventListenerMethod((JSFunction)p.getParent().getParent())) {
      JSFunction fun = 
        expr instanceof JSReferenceExpression ref && ref.resolve() instanceof JSFunction fn ? fn :
        expr instanceof JSFunctionExpression fn ? fn :
        null;
      if (fun != null) {
        JSParameterList parameterList = fun.getParameterList();

        if (parameterList != null) {
          JSParameter[] parameters = parameterList.getParameterVariables();
          boolean invalidArgs = parameters.length == 0;

          if (!invalidArgs && parameters.length > 1) {
            for (int i = parameters.length - 1; i > 0; --i) {
              if (!parameters[i].isRest() && parameters[i].getInitializer() == null) {
                invalidArgs = true;
                break;
              }
            }
          }


          if (invalidArgs) {
            PsiElement expr_;
            if (expr instanceof JSFunctionExpression) {
              expr_ = ((JSFunctionExpression)expr).getParameterList();
            }
            else {
              expr_ = expr;
            }
            registerProblem(
              expr_,
              FlexBundle.message("javascript.callback.signature.mismatch"),
              ProblemHighlightType.WEAK_WARNING
            );
            return false;
          }
          else {
            final JSClass expectedEventClass = calcNontrivialExpectedEventType(expr);
            JSType paramType = parameters[0].getJSType();
            final String actualParameterType = paramType != null ? paramType.getResolvedTypeText() : null;

            if (expectedEventClass == null) {
              if (!ActionScriptResolveUtil.isAssignableType(FlexCommonTypeNames.FLASH_EVENT_FQN, actualParameterType, parameters[0]) &&
                  !ActionScriptResolveUtil.isAssignableType(FlexCommonTypeNames.STARLING_EVENT_FQN, actualParameterType, parameters[0])) {
                registerProblem(
                  expr instanceof JSFunctionExpression ? parameters[0] : expr,
                  FlexBundle.message("javascript.callback.signature.mismatch"),
                  ProblemHighlightType.WEAK_WARNING
                );
                return false;
              }
            }
            else {
              if (!ActionScriptResolveUtil.isAssignableType(actualParameterType, expectedEventClass.getQualifiedName(), parameters[0])) {
                registerProblem(
                  expr instanceof JSFunctionExpression ? parameters[0] : expr,
                  FlexBundle.message("javascript.callback.signature.mismatch.event.class", expectedEventClass.getQualifiedName()),
                  ProblemHighlightType.WEAK_WARNING
                );
                return false;
              }
            }
          }
        }
      }
    }
    return isAssignable;
  }

  private static boolean isAddEventListenerMethod(final JSFunction method) {
    if (ActionScriptResolveUtil.ADD_EVENT_LISTENER_METHOD.equals(method.getName())) {
      PsiElement methodParent = method.getParent();
      if (methodParent instanceof JSClass declaringClass) {
        if (ActionScriptResolveUtil
              .isAssignableType(FlexCommonTypeNames.FLASH_IEVENT_DISPATCHER_FQN, declaringClass.getQualifiedName(), method)
            || ActionScriptClassResolver.isParentClass(declaringClass, FlexCommonTypeNames.STARLING_EVENT_DISPATCHER_FQN, false)) {
          return true;
        }
      }
    }
    return false;
  }

  private static @Nullable JSClass calcNontrivialExpectedEventType(JSExpression expr) {
    JSExpression prevExpr = PsiTreeUtil.findChildOfAnyType(expr.getParent(), JSExpression.class);

    String type = null;
    JSExpression adHocQualifierExpr = null;

    if (prevExpr instanceof JSReferenceExpression && prevExpr != expr) {
      PsiElement constantRef = ((JSReferenceExpression)prevExpr).resolve();

      if (constantRef instanceof JSVariable) {
        final String initializerText = ((JSVariable)constantRef).getLiteralOrReferenceInitializerText();
        if (initializerText != null &&
            (StringUtil.startsWith(initializerText, "'") ||
             StringUtil.startsWith(initializerText, "\"")
            )) {
          type = StringUtil.stripQuotesAroundValue(initializerText);
        }
      }

      adHocQualifierExpr = ((JSReferenceExpression)prevExpr).getQualifier();
    } else if (prevExpr instanceof JSLiteralExpression) {
      type = StringUtil.stripQuotesAroundValue(prevExpr.getText());
    }

    if (type != null) {
      JSExpression methodExpression = ((JSCallExpression)expr.getParent().getParent()).getMethodExpression();
      if (methodExpression instanceof JSReferenceExpression) {
        JSClass clazz = ActionScriptSmartCompletionContributor.findClassOfQualifier((JSReferenceExpression)methodExpression);

        if (clazz != null) {
          Map<String,String> eventsMap = ActionScriptSmartCompletionContributor.getEventsMap(clazz);
          String qName = eventsMap.get(type);
          if (qName != null) {
            PsiElement classFromNamespace = ActionScriptResolveUtil.findClassFromNamespace(qName, clazz);
            if (classFromNamespace instanceof JSClass) return (JSClass)classFromNamespace;
            // if uncomment next 2 lines then the following event listener parameter won't be highlighted with warning
            // new Sprite().addEventListener(ErrorEvent.ERROR, function(e:AccelerometerEvent):void{})
            //} else if (ActionScriptResolveUtil.isParentClass(clazz, "flash.events.EventDispatcher", true)) {
            //  adHocQualifierExpr = null;
          }
        }
      }
    }

    if (adHocQualifierExpr instanceof JSReferenceExpression) {
      PsiElement resolve = ((JSReferenceExpression)adHocQualifierExpr).resolve();
      if (resolve instanceof JSClass clazz) {
        if (ActionScriptClassResolver.isParentClass(clazz, FlexCommonTypeNames.FLASH_EVENT_FQN, false) ||
            ActionScriptClassResolver.isParentClass(clazz, FlexCommonTypeNames.STARLING_EVENT_FQN, false)) {
          return clazz;
        }
      }
    }

    return null;
  }

  @Override
  public void checkTypesInForIn(@NotNull JSForInStatement node) {
    if (!node.isForEach()) {
      final JSVarStatement statement = node.getVarDeclaration();

      if (statement != null) {
        final PsiFile containingFile = node.getContainingFile();
        final JSExpression collectionExpression = node.getCollectionExpression();
        final String expressionType = ActionScriptResolveUtil.getQualifiedExpressionType(collectionExpression, containingFile);

        if (ActionScriptResolveUtil.isAssignableType(ValidateTypesUtil.FLASH_UTILS_DICTIONARY, expressionType, containingFile)) {
          return;
        }

        for (JSVariable var : statement.getVariables()) {
          final PsiElement typeElement = var.getTypeElement();
          final String typeElementText = typeElement == null ? null : typeElement.getText();

          if (typeElementText != null &&
              isValidArrayIndexType(typeElementText) &&
              ActionScriptResolveUtil.isAssignableType("Array", expressionType, containingFile)) {
            continue;
          }

          if (typeElement != null &&
              (OBJECT_CLASS_NAME.equals(typeElementText) ||
               ANY_TYPE.equals(typeElementText) ||
               OBJECT_CLASS_NAME.equals(expressionType) && !STRING_CLASS_NAME.equals(typeElementText))) {
            myReporter.registerProblem(typeElement, null, JavaScriptBundle.message("javascript.incorrect.array.type.in.for-in"),
                                       ProblemHighlightType.WEAK_WARNING);
            continue;
          }

          checkTypeIs(typeElement, typeElement, "XMLList".equals(expressionType) ? "XML" : "String");
        }
      }
    }
  }

  private static boolean isValidArrayIndexType(final String type) {
    return "String".equals(type) ||
           "int".equals(type) ||
           "uint".equals(type) ||
           "Number".equals(type);
  }

  private void checkTypeIs(PsiElement type, PsiElement node, String typeName) {
    if (type instanceof JSReferenceExpression) {
      checkTypeIs((JSExpression)type, node, typeName);
    }
    else if (type != null) {
      myReporter.registerProblem(node, null, JavaScriptBundle.message("javascript.incorrect.variable.type.mismatch", typeName, type.getText()),
                                 getHighlightTypeForTypeOrSignatureProblem(node));
    }
  }

  private void checkTypeIs(JSExpression rOperand, PsiElement node, String typeName) {
    String expressionType = ActionScriptResolveUtil.getQualifiedExpressionType(rOperand, rOperand.getContainingFile());
    if (!typeName.equals(expressionType) && !ANY_TYPE.equals(expressionType)) {
      myReporter.registerProblem(node, null, JavaScriptBundle.message("javascript.incorrect.variable.type.mismatch", typeName, expressionType),
                                 getHighlightTypeForTypeOrSignatureProblem(node));
    }
  }

  @Override
  public void checkIfProperTypeReference(JSExpression rOperand) {
    String expressionType = ActionScriptResolveUtil.getQualifiedExpressionType(rOperand, rOperand.getContainingFile());
    if (!"Class".equals(expressionType) && !ANY_TYPE.equals(expressionType)) {
      myReporter.registerProblem(rOperand, null, FlexBundle.message("actionscript.binary.operand.type.mismatch", "Class", expressionType),
                                 getHighlightTypeForTypeOrSignatureProblem(rOperand));
    }
  }

  static void checkExpressionIsAssignableToType(@NotNull JSTypeChecker checker,
                                                @NotNull JSExpression expression,
                                                @NotNull String type,
                                                @NotNull String problemKey,
                                                boolean widenLiteralTypes) {
    if ("*".equals(type)) return;
    JSType jsType = JSTypeParser.createType(expression.getProject(), type, JSTypeSourceFactory.createTypeSource(expression));
    checker.checkExpressionIsAssignableToTypeAndReportError(expression, jsType, problemKey, null, widenLiteralTypes);
  }

  /**
   * The compiler generates accessors for a bindable class, so its accessor pairs can differ.
   */
  @Override
  public boolean canCompareAccessorTypes(@NotNull JSClass jsClass) {
    return !ActionScriptResolveUtil.isImplicitlyDeclaringEventDispatcher(jsClass.getAttributeList());
  }
}
