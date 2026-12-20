package com.intellij.lang.javascript.flex

import com.intellij.lang.javascript.psi.JSElement
import com.intellij.lang.javascript.psi.JSLiteralExpression
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList
import com.intellij.lang.javascript.psi.impl.JSReferenceSet
import com.intellij.lang.javascript.psi.resolve.JSResolveResult
import com.intellij.lang.javascript.psi.resolve.JSSinkResolveProcessor
import com.intellij.lang.javascript.psi.resolve.ResultSink
import com.intellij.openapi.components.service
import com.intellij.psi.PsiElement
import com.intellij.util.application
import org.jetbrains.annotations.ApiStatus

@ApiStatus.Internal
interface ActionScriptPsiExtensions {
  companion object {
    @JvmStatic
    fun getInstance(): ActionScriptPsiExtensions =
      application.service<ActionScriptPsiExtensions>()
  }

  fun findClassFromNamespace(qname: String, context: PsiElement): PsiElement?
  fun checkActionScriptQualifiedNameHasNecessaryImport(element: PsiElement?, importElement: JSElement?, placeTopParent: PsiElement?, place: PsiElement?, name: String): Pair<JSElement?, JSResolveResult.ProblemKind?>?
  fun newDuplicateCheckProcessor(name: String, place: PsiElement, scope: PsiElement?, decl: PsiElement): JSSinkResolveProcessor?
  fun newCollectMembersToImplementProcessor(sink: ResultSink): JSSinkResolveProcessor?
  fun calcNamespaceId(attributeList: JSAttributeList, namespace: String, element: PsiElement): String?
  fun calcNamespaceReference(element: JSElement): String?
  fun createJSDocReferenceSet(holder: PsiElement, text: String?, soft: Boolean): JSReferenceSet?
  fun createStringLiteralReferenceSet(element: JSLiteralExpression): JSReferenceSet?
}

class ActionScriptPsiExtensionsNoOp : ActionScriptPsiExtensions {
  override fun findClassFromNamespace(qname: String, context: PsiElement): PsiElement? = null
  override  fun checkActionScriptQualifiedNameHasNecessaryImport(element: PsiElement?, importElement: JSElement?, placeTopParent: PsiElement?, place: PsiElement?, name: String): Pair<JSElement?, JSResolveResult.ProblemKind?>? = null
  override fun newDuplicateCheckProcessor(name: String, place: PsiElement, scope: PsiElement?, decl: PsiElement): JSSinkResolveProcessor? = null
  override fun newCollectMembersToImplementProcessor(sink: ResultSink): JSSinkResolveProcessor? = null
  override fun calcNamespaceId(attributeList: JSAttributeList, namespace: String, element: PsiElement): String? = null
  override fun calcNamespaceReference(element: JSElement): String? = null
  override fun createJSDocReferenceSet(holder: PsiElement, text: String?, soft: Boolean): JSReferenceSet? = null
  override fun createStringLiteralReferenceSet(element: JSLiteralExpression): JSReferenceSet? = null
}