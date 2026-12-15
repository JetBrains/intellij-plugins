// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight

import com.intellij.javascript.testFramework.web.WebFrameworkTestModule
import com.intellij.polySymbols.testFramework.LookupElementInfo
import org.angular2.Angular2Fixture
import org.angular2.TypeScriptServiceKind
import org.angular2.angular2Fixture
import org.junit.jupiter.api.BeforeEach

/**
 * The base of the Angular completion tests of the `completion` test data directory.
 * See [Angular2CompletionTest] and [Angular2CompletionEssentialsTest].
 */
abstract class Angular2CompletionTestBase(serviceKind: TypeScriptServiceKind) {

  protected val angular: Angular2Fixture by angular2Fixture("completion", serviceKind)

  @BeforeEach
  fun setUp() {
    // Let's ensure we don't get PolySymbols registry stack overflows randomly
    angular.enableIdempotenceChecksOnEveryCache()
  }

  protected fun notAnElement(it: LookupElementInfo): Boolean = !it.lookupString.startsWith("<")

  protected fun doBasicCompletionTest(vararg modules: WebFrameworkTestModule, dir: Boolean = false, extension: String = "ts") =
    doTypingTest(null, *modules, dir = dir, extension = extension)

  protected fun doTypingTest(toType: String? = null, vararg modules: WebFrameworkTestModule, dir: Boolean = false, extension: String = "ts") {
    angular.doConfiguredTest(*modules, checkResult = true, dir = dir, extension = extension) {
      completeBasic()
      if (toType != null) type(toType)
    }
  }

}
