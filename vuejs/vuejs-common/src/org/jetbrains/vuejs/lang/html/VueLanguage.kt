// Copyright 2000-2020 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.jetbrains.vuejs.lang.html

import com.intellij.javascript.web.common.WebFramework
import com.intellij.javascript.web.common.html.WebFrameworkHtmlDialect
import org.jetbrains.annotations.Nls

private const val VUE_FRAMEWORK_ID: String = "vue"
const val VUE_FRAMEWORK_DISPLAY_NAME: String = "Vue"

object VueLanguage :
  WebFrameworkHtmlDialect("Vue") {

  /**
   * The full Vue plugin registers the framework. The basic Vue plugin has no framework, so the lookup by id gives
   * an unregistered framework and logs no error.
   */
  override val framework: WebFramework
    get() = WebFramework.get(VUE_FRAMEWORK_ID)

  override val frameworkDisplayName: @Nls String
    get() = VUE_FRAMEWORK_DISPLAY_NAME

  override val runsEditorActionsOnFrontend: Boolean
    get() = true
}
