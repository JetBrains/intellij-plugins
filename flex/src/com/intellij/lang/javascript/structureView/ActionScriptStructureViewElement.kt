// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.intellij.lang.javascript.structureView

import com.intellij.ide.structureView.StructureViewTreeElement
import com.intellij.lang.javascript.psi.JSDefinitionExpression
import com.intellij.lang.javascript.psi.JSElementBase
import com.intellij.lang.javascript.psi.JSFunction
import com.intellij.lang.javascript.psi.JSPsiElementBase
import com.intellij.lang.javascript.psi.JSQualifiedName
import com.intellij.lang.javascript.psi.JSType
import com.intellij.lang.javascript.psi.JSVariable
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList
import com.intellij.lang.javascript.psi.ecmal4.JSClass
import com.intellij.lang.javascript.psi.ecmal4.JSIncludeDirective
import com.intellij.lang.javascript.psi.ecmal4.JSPackageStatement
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil
import com.intellij.lang.javascript.psi.types.JSAnyType
import com.intellij.lang.javascript.psi.types.JSContext
import com.intellij.navigation.ItemPresentation
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.util.containers.MultiMap

/**
 * Shows the declarations of a package on the top level, and the declarations of an included file in place of the `include` directive.
 */
class ActionScriptStructureViewElement private constructor(
  elements: List<PsiElement>,
  presentation: ItemPresentation?,
  inherited: Boolean,
) : JSStructureViewElement(elements, presentation, true, inherited) {
  constructor(element: PsiElement) : this(listOf(element), null, false)

  override fun createPresentation(): JSStructureItemPresentation = ActionScriptStructureViewElementPresentation(this)

  override fun copyWithInheritedImpl(): JSStructureViewElementBase =
    ActionScriptStructureViewElement(allElements, presentation, true)

  override fun createStructureViewElement(element: PsiElement): JSStructureViewElementBase = ActionScriptStructureViewElement(element)

  override fun collectMyElements(outChildrenNames: MutableSet<String>,
                                 ns: JSQualifiedName?,
                                 contextFile: PsiFile?): List<StructureViewTreeElement> {
    val children = collectChildren(allElements, contextFile, false)
    outChildrenNames.addAll(children.keySet())
    return children.entrySet().flatMap { (_, sameNameElements) ->
      groupByContext(sameNameElements.map { it.element }).map { ActionScriptStructureViewElement(it, null, false) }
    }
  }

  private fun collectChildren(elements: List<PsiElement>,
                              contextFile: PsiFile?,
                              firstOnly: Boolean): MultiMap<String, PsiElementWithNodeProvider> {
    val visitedFiles = hashSetOf(contextFile)
    val children = MultiMap.createLinked<String, PsiElementWithNodeProvider>()
    fillChildrenElement(elements, children, { getChildElements(it, visitedFiles) }, { element, name ->
      addElement(children, element, name)
      true
    }, firstOnly)
    return children
  }

  private fun getChildElements(element: PsiElement, visitedFiles: MutableSet<PsiFile?>): Collection<PsiElement> {
    val includedFile = (element as? JSIncludeDirective)?.resolveFile() ?: return getPsiOrStubChildren(element)
    return if (visitedFiles.add(includedFile)) getPsiOrStubChildren(includedFile) else emptyList()
  }

  /**
   * One element shows all declarations with the same name, for example a getter and a setter.
   * The static declarations get their own element if the class also has an instance member with this name.
   */
  private fun groupByContext(elements: List<PsiElement>): List<List<PsiElement>> {
    val (static, other) = elements.partition { it is JSPsiElementBase && it.jsContext == JSContext.STATIC }
    val hasInstanceMember = other.any { it is JSPsiElementBase && it.jsContext == JSContext.INSTANCE }
    return if (static.isEmpty() || !hasInstanceMember) listOf(elements) else listOf(static, other)
  }

  override fun getName(element: PsiElement, count: Int): String? {
    if (element is JSPackageStatement) return null
    // an assignment in a method is not a declaration
    if (element is JSDefinitionExpression &&
        PsiTreeUtil.getContextOfType(PsiTreeUtil.getContextOfType(element, JSFunction::class.java), JSClass::class.java) != null) {
      return null
    }
    return super.getName(element, count)
  }

  override fun hasStructureElements(element: PsiElement?): Boolean =
    element != null && !collectChildren(listOf(element), element.containingFile, true).isEmpty

  override fun getInherited(): List<StructureViewTreeElement> {
    val aClass = value as? JSClass ?: return emptyList()
    return super.getInherited().filter { isAccessible((it as JSStructureViewElementBase).value, aClass) }
  }

  private fun isAccessible(member: PsiElement?, place: PsiElement): Boolean =
    member !is JSElementBase ||
    member.accessType != JSAttributeList.AccessType.PACKAGE_LOCAL ||
    ActionScriptResolveUtil.isAccessibleFromCurrentActionScriptPackage(member, place)
}

/**
 * Shows the types in the ActionScript style: without a space after the colon, and with `*` for a missing type.
 */
private class ActionScriptStructureViewElementPresentation(element: JSStructureViewElementBase) : JSStructureItemPresentation(element) {
  override fun buildPresentationForElement(psiElement: PsiElement): String? {
    val presentation = super.buildPresentationForElement(psiElement) ?: return null
    return when (psiElement) {
      is JSFunction if !psiElement.isSetProperty && !psiElement.isConstructor -> withType(presentation, psiElement.returnType)
      is JSFunction -> presentation.replace(": ", ":")
      is JSVariable -> withType(presentation, psiElement.jsType)
      else -> presentation
    }
  }

  private fun withType(presentation: String, type: JSType?): String =
    presentation.replace(": ", ":") + if (type == null || type is JSAnyType && !presentation.endsWith("*")) ":*" else ""
}
