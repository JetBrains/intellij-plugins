package org.angular2.lang.html

import com.intellij.lang.LanguageExtension
import com.intellij.psi.impl.source.html.HtmlFileImpl
import com.intellij.psi.stubs.LanguageStubDefinition
import com.intellij.psi.stubs.PsiFileStub
import com.intellij.psi.tree.IStubFileElementType

abstract class Angular2TemplateFileElementTypeBase(language: Angular2TemplateLanguageBase)
  : IStubFileElementType<PsiFileStub<HtmlFileImpl>>(
  "${if (language.svgDialect) "svg" else "html"}.angular${language.id.filter { it.isDigit() }}",
  language
) {
  /**
   * The backend registers the stub definition of [Angular2HtmlLanguage]. The frontend builds no stubs and has none.
   */
  override fun getStubVersion(): Int {
    return STUB_DEFINITIONS.forLanguage(Angular2HtmlLanguage)?.stubVersion ?: 0
  }

  private companion object {
    private val STUB_DEFINITIONS = LanguageExtension<LanguageStubDefinition>("com.intellij.languageStubDefinition")
  }
}
