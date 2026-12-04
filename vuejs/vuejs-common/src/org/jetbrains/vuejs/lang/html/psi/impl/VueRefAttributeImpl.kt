// Copyright 2000-2022 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.lang.html.psi.impl

import com.intellij.lang.ASTNode
import com.intellij.lang.javascript.psi.JSType
import com.intellij.lang.javascript.psi.ecma6.impl.JSLocalImplicitElementImpl
import com.intellij.lang.javascript.psi.stubs.JSImplicitElement
import com.intellij.openapi.util.TextRange
import com.intellij.pom.PomRenameableTarget
import com.intellij.pom.PomTarget
import com.intellij.pom.PomTargetPsiElement
import com.intellij.pom.PsiDeclaredTarget
import com.intellij.psi.PsiElement
import com.intellij.psi.impl.source.xml.XmlStubBasedAttributeBase
import com.intellij.psi.tree.IElementType
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import com.intellij.psi.util.PsiModificationTracker
import com.intellij.psi.util.startOffset
import org.jetbrains.vuejs.codeInsight.ATTR_DIRECTIVE_PREFIX
import org.jetbrains.vuejs.codeInsight.attributes.VueAttributeNameParser.VueDirectiveKind
import org.jetbrains.vuejs.lang.VuePsiResolveSupport
import org.jetbrains.vuejs.lang.html.psi.VueRefAttribute

class VueRefAttributeImpl : XmlStubBasedAttributeBase<VueRefAttributeStubImpl>, VueRefAttribute {

  constructor(
    stub: VueRefAttributeStubImpl,
    nodeType: IElementType,
  ) : super(stub, nodeType)

  constructor(node: ASTNode) : super(node)

  override fun getValue(): String? =
    stub?.value ?: super.getValue()

  override val isList: Boolean
    get() = stub?.isList ?: (parent.getAttribute(V_FOR_NAME) != null)

  override val containingTagName: String
    get() = stub?.containingTagName ?: parent.name

  override val implicitElement: JSImplicitElement?
    get() = CachedValuesManager.getCachedValue(this) {
      CachedValueProvider.Result(
        value
          ?.trim()
          ?.takeIf { it.isNotEmpty() }
          ?.let { name ->
            VuePsiResolveSupport.getInstance().findScriptSetupRefElement(this, name)
            //?: findSetupVar(name) // TODO implement support for references from setup() method
            ?: VueRefDeclarationImpl(name, VuePsiResolveSupport.getInstance().resolveRefTagType(this), this,
                                  JSImplicitElement.Type.Property)
          },
        PsiModificationTracker.MODIFICATION_COUNT)
    }

  private class VueRefDeclarationImpl(
    name: String,
    jsType: JSType?,
    provider: PsiElement,
    kind: JSImplicitElement.Type,
  ) : JSLocalImplicitElementImpl(name, jsType, provider, kind),
      VueRefAttribute.VueRefDeclaration,
      PomRenameableTarget<PsiElement>,
      PomTargetPsiElement,
      PsiDeclaredTarget {

    override fun setName(name: String): PsiElement {
      val vueRefAttribute = myProvider as VueRefAttribute
      vueRefAttribute.setValue(name)
      return vueRefAttribute.implicitElement!!
    }

    override fun getNavigationElement(): PsiElement {
      return (myProvider as VueRefAttribute).valueElement ?: super.getNavigationElement()
    }

    override fun getNameIdentifierRange(): TextRange? =
      (myProvider as VueRefAttribute).valueElement?.let { it.valueTextRange?.shiftLeft(it.startOffset) }

    override fun getTextRange(): TextRange =
      (myProvider as VueRefAttribute).valueElement?.valueTextRange ?: TextRange.EMPTY_RANGE

    override fun isEquivalentTo(another: PsiElement?): Boolean =
      when (another) {
        is VueRefDeclarationImpl -> equals(another)
        is JSImplicitElement -> equals(another.parent)
        else -> false
      }

    override fun getTarget(): PomTarget = this
  }

  companion object {
    private val V_FOR_NAME = ATTR_DIRECTIVE_PREFIX + VueDirectiveKind.FOR.directiveName
  }

}