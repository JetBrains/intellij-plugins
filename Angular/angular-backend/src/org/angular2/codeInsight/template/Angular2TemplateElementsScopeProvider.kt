// Copyright 2000-2020 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.angular2.codeInsight.template

import com.intellij.codeInsight.completion.CompletionUtil
import com.intellij.lang.javascript.psi.JSExpression
import com.intellij.lang.javascript.psi.JSFunctionExpression
import com.intellij.lang.javascript.psi.JSLiteralExpression
import com.intellij.lang.javascript.psi.JSParameter
import com.intellij.lang.javascript.psi.JSProperty
import com.intellij.lang.javascript.psi.JSPsiElementBase
import com.intellij.lang.javascript.psi.resolve.JSResolveResult
import com.intellij.lang.javascript.psi.stubs.JSImplicitElement
import com.intellij.lang.javascript.psi.stubs.impl.JSImplicitElementImpl
import com.intellij.polySymbols.PolySymbol
import com.intellij.polySymbols.js.JS_SYMBOLS
import com.intellij.polySymbols.utils.withNavigationTarget
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.ResolveResult
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import com.intellij.psi.util.PsiModificationTracker
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.psi.util.parentOfType
import com.intellij.psi.xml.XmlAttribute
import com.intellij.psi.xml.XmlTag
import com.intellij.util.asSafely
import com.intellij.util.containers.Stack
import org.angular2.Angular2DecoratorUtil.isHostBinding
import org.angular2.Angular2InjectionUtils
import org.angular2.codeInsight.blocks.BLOCK_FOR
import org.angular2.codeInsight.blocks.BLOCK_LET
import org.angular2.lang.expr.psi.Angular2BlockParameter
import org.angular2.lang.expr.psi.Angular2RecursiveVisitor
import org.angular2.lang.expr.psi.Angular2TemplateBindings
import org.angular2.lang.html.parser.Angular2AttributeNameParser
import org.angular2.lang.html.parser.Angular2AttributeType.LET
import org.angular2.lang.html.parser.Angular2AttributeType.REFERENCE
import org.angular2.lang.html.parser.Angular2AttributeType.TEMPLATE_BINDINGS
import org.angular2.lang.html.psi.Angular2HtmlBlock
import org.angular2.lang.html.psi.Angular2HtmlBlockParameters
import org.angular2.lang.html.psi.Angular2HtmlLet
import org.angular2.lang.html.psi.Angular2HtmlRecursiveElementVisitor
import org.angular2.lang.html.psi.Angular2HtmlReference
import org.angular2.lang.html.psi.Angular2HtmlTemplateBindings
import java.util.function.Consumer

internal class Angular2TemplateElementsScopeProvider : Angular2TemplateScopesProvider() {
  override fun getScopes(element: PsiElement, hostElement: PsiElement?): List<Angular2TemplateScope> {
    // drop host element if it is a host binding
    val hostElement = hostElement?.takeIf {
      it.asSafely<JSLiteralExpression>()?.context?.asSafely<JSProperty>()?.let(::isHostBinding) != true
    }
    val hostFile = CompletionUtil.getOriginalOrSelf(hostElement ?: element).containingFile
    val isInjected = hostElement != null
    val templateRootScope = CachedValuesManager.getCachedValue(hostFile) {
      val result: Angular2TemplateElementScope
      if (!isInjected) {
        result = Angular2TemplateScopeBuilder(hostFile).topLevelScope
      }
      else {
        result = Angular2ForeignTemplateScopeBuilder(hostFile).topLevelScope
      }
      CachedValueProvider.Result.create(result, PsiModificationTracker.MODIFICATION_COUNT, hostFile)
    }
    return listOfNotNull(templateRootScope.findBestMatchingTemplateScope(hostElement ?: element))
  }

  private class Angular2TemplateElementScope(private val root: PsiElement, parent: Angular2TemplateElementScope?) :
    Angular2TemplateScope(parent) {

    private val elements = ArrayList<JSPsiElementBase>()
    private val myRange = root.textRange

    init {
      if (parent != null) {
        assert(parent.myRange.contains(myRange))
      }
    }

    override val source: PsiElement
      get() = root

    override val symbols = ArrayList<PolySymbol>()

    override fun resolve(consumer: Consumer<in ResolveResult>) {
      elements.forEach { el -> consumer.accept(JSResolveResult(el)) }
    }

    fun add(element: JSPsiElementBase) {
      elements.add(element)
    }

    fun add(symbol: PolySymbol) {
      assert(symbol.kind == JS_SYMBOLS)
      symbols.add(symbol)
    }

    fun findBestMatchingTemplateScope(element: PsiElement): Angular2TemplateElementScope? {
      if (!myRange.contains(element.textOffset)) {
        return null
      }
      var curScope: Angular2TemplateElementScope? = null
      var innerScope: Angular2TemplateElementScope? = this
      while (innerScope != null) {
        curScope = innerScope
        innerScope = null
        for (child in curScope.getChildren()) {
          if (child is Angular2TemplateElementScope && child.myRange.contains(element.textOffset)) {
            innerScope = child
            break
          }
        }
      }
      if (PsiTreeUtil.getParentOfType(element, Angular2HtmlTemplateBindings::class.java) != null && curScope != this) {
        curScope = curScope?.parent as Angular2TemplateElementScope?
      }
      else if (element.parentOfType<Angular2BlockParameter>(true)
          ?.let { it.isPrimaryExpression && it.block?.name != BLOCK_LET } == true) {
        curScope = curScope?.parent as Angular2TemplateElementScope?
      }
      return curScope
    }

    override fun equals(other: Any?): Boolean =
      other is Angular2TemplateElementScope
      && other.root == root
      && other.myRange == myRange

    override fun hashCode(): Int =
      root.hashCode()
  }

  private open class Angular2BaseScopeBuilder(private val myTemplateFile: PsiFile) : Angular2HtmlRecursiveElementVisitor() {
    private val scopes = Stack<Angular2TemplateElementScope>()

    val topLevelScope: Angular2TemplateElementScope
      get() {
        myTemplateFile.accept(this)
        assert(scopes.size == 1)
        return scopes.peek()
      }

    init {
      scopes.add(Angular2TemplateElementScope(myTemplateFile, null))
    }

    override fun visitElement(element: PsiElement) {
      if (element is JSExpression) {
        element.accept(expressionVisitor)
      }
      else {
        super.visitElement(element)
      }
    }

    fun currentScope(): Angular2TemplateElementScope {
      return scopes.peek()
    }

    fun popScope() {
      scopes.pop()
    }

    fun pushScope(tagOrBlock: PsiElement) {
      scopes.push(Angular2TemplateElementScope(tagOrBlock, currentScope()))
    }

    fun addElement(element: JSPsiElementBase) {
      currentScope().add(element)
    }

    fun addSymbol(symbol: PolySymbol) {
      currentScope().add(symbol)
    }

    fun prevScope(): Angular2TemplateElementScope {
      return scopes[scopes.size - 2]
    }

    protected val expressionVisitor = object : Angular2RecursiveVisitor() {

      override fun visitAngular2BlockParameter(parameter: Angular2BlockParameter) {
        parameter.variables.forEach(::addElement)
      }

      override fun visitJSFunctionExpression(node: JSFunctionExpression) {
        pushScope(node)
        super.visitJSFunctionExpression(node)
        popScope()
      }

      override fun visitJSParameter(node: JSParameter) {
        addElement(node)
      }

    }
  }

  private class Angular2TemplateScopeBuilder(templateFile: PsiFile) : Angular2BaseScopeBuilder(templateFile) {

    override fun visitXmlTag(tag: XmlTag) {
      val isTemplateTag = tag.children.any { it is Angular2HtmlTemplateBindings } || isTemplateTag(tag)
      if (isTemplateTag) {
        pushScope(tag)
      }
      super.visitXmlTag(tag)
      if (isTemplateTag) {
        popScope()
      }
    }

    override fun visitReference(reference: Angular2HtmlReference) {
      val `var` = reference.variable
                  ?: return
      if (isTemplateTag(reference.parent)) {
        // References on ng-template are visible within parent scope
        prevScope().add(`var`)
      }
      else {
        currentScope().add(`var`)
      }
    }

    override fun visitLet(variable: Angular2HtmlLet) {
      variable.variable?.let { addElement(it) }
    }

    override fun visitTemplateBindings(bindings: Angular2HtmlTemplateBindings) {
      for (b in bindings.bindings.bindings) {
        if (b.keyIsVar() && b.variableDefinition != null) {
          addElement(b.variableDefinition!!)
        }
        b.expression?.accept(expressionVisitor)
      }
    }

    override fun visitBlock(block: Angular2HtmlBlock) {
      val blockName = block.getName()
      if (blockName == BLOCK_LET) {
        // Do not create scope or visit children for @let
        block.parameters.getOrNull(0)?.variables?.firstOrNull()?.let {
          addElement(it)
          it.initializer?.accept(expressionVisitor)
        }
        return
      }
      pushScope(block)
      super.visitBlock(block)
      if (blockName == BLOCK_FOR) {
        block.definition
          ?.implicitVariables
          ?.forEach { addSymbol(it.withNavigationTarget(block)) }
      }
      popScope()
    }

    override fun visitBlockParameters(blockParameters: Angular2HtmlBlockParameters) {
      blockParameters.accept(expressionVisitor)
    }
  }

  private class Angular2ForeignTemplateScopeBuilder(templateFile: PsiFile) : Angular2BaseScopeBuilder(templateFile) {

    override fun visitXmlTag(tag: XmlTag) {
      val isTemplateTag = tag.children.any { it is XmlAttribute && it.name.startsWith("*") }
                          || isTemplateTag(tag)
      if (isTemplateTag) {
        pushScope(tag)
      }
      super.visitXmlTag(tag)
      if (isTemplateTag) {
        popScope()
      }
    }

    override fun visitXmlAttribute(attribute: XmlAttribute) {
      val parent = attribute.parent
                   ?: return
      val info = Angular2AttributeNameParser.parse(attribute.name, parent)
      when (info.type) {
        REFERENCE -> addReference(attribute, info, isTemplateTag(parent))
        LET -> addVariable(attribute, info)
        TEMPLATE_BINDINGS -> addTemplateBindings(attribute)
        else -> {}
      }
    }

    fun addReference(
      attribute: XmlAttribute,
      info: Angular2AttributeNameParser.AttributeInfo,
      isTemplateTag: Boolean,
    ) {
      val `var` = createVariable(info.name, attribute)
      if (isTemplateTag) {
        // References on ng-template are visible within parent scope
        prevScope().add(`var`)
      }
      else {
        currentScope().add(`var`)
      }
    }

    fun addVariable(attribute: XmlAttribute, info: Angular2AttributeNameParser.AttributeInfo) {
      addElement(createVariable(info.name, attribute))
    }

    fun addTemplateBindings(attribute: XmlAttribute) {
      val bindings = Angular2InjectionUtils.findInjectedAngularExpression(attribute, Angular2TemplateBindings::class.java)
                     ?: return
      for (b in bindings.bindings) {
        if (b.keyIsVar()) {
          b.variableDefinition?.let { addElement(it) }
        }
      }
    }

    private fun createVariable(
      name: String,
      contributor: PsiElement,
    ): JSImplicitElement {
      return JSImplicitElementImpl.Builder(name, contributor)
        .setType(JSImplicitElement.Type.Variable)
        .setProperties(JSImplicitElement.Property.Constant)
        .toImplicitElement()
    }
  }
}

internal fun getTemplateElementsScopeFor(element: PsiElement): Angular2TemplateScope? =
  Angular2TemplateScopesResolver
    .getScopes(element, listOf(Angular2TemplateElementsScopeProvider()))
    .firstOrNull()