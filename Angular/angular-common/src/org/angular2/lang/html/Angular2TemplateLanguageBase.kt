package org.angular2.lang.html

import com.intellij.javascript.web.common.WebFramework
import com.intellij.javascript.web.common.html.WebFrameworkHtmlDialect
import com.intellij.lang.Language
import org.angular2.lang.Angular2LangUtil
import org.jetbrains.annotations.Nls

abstract class Angular2TemplateLanguageBase(baseLanguage: Language, id: String) : WebFrameworkHtmlDialect(baseLanguage, id), Angular2HtmlDialect {
  override val svgDialect: Boolean
    get() = false

  /**
   * Only the backend registers the Angular framework. On the split-mode frontend, the lookup by id gives
   * an unregistered framework and logs no error.
   */
  override val framework: WebFramework
    get() = WebFramework.get(Angular2LangUtil.ANGULAR_FRAMEWORK_ID)

  override val frameworkDisplayName: @Nls String
    get() = Angular2LangUtil.ANGULAR_FRAMEWORK_DISPLAY_NAME

  override val runsEditorActionsOnFrontend: Boolean
    get() = true
}