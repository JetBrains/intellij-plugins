package org.angular2.lang.html

import com.intellij.javascript.web.common.html.WebFrameworkHtmlFileType
import icons.AngularIcons
import javax.swing.Icon

abstract class Angular2TemplateFileTypeBase(language: Angular2TemplateLanguageBase)
  : WebFrameworkHtmlFileType(language, "Angular${language.templateSyntax.version}${if (language.svgDialect) "Svg" else "Html"}",
                             if (language.svgDialect) "svg" else "html") {

  override fun getIcon(): Icon = AngularIcons.Angular2
}