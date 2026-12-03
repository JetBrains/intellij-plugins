package org.angular2.css

import com.intellij.testFramework.junit5.TestApplication
import org.angular2.Angular2Fixture
import org.angular2.TestServiceKinds
import org.angular2.TypeScriptServiceKind
import org.angular2.TypeScriptServiceKind.None
import org.angular2.TypeScriptServiceKind.TsGoProxy
import org.angular2.TypeScriptServiceKind.TsKotlin
import org.angular2.TypeScriptServiceKind.TsKotlinLs
import org.angular2.angular2Fixture
import org.junit.jupiter.api.Test

@TestApplication
@TestServiceKinds(None, TsKotlin, TsKotlinLs, TsGoProxy)
class Angular2CssUsageHighlightingTest(serviceKind: TypeScriptServiceKind) {

  private val angular: Angular2Fixture by angular2Fixture("css/usageHighlighting", serviceKind)

  @Test
  fun testClassFromBinding() = angular.doUsageHighlightingTest()

  @Test
  fun testClassFromCss() = angular.doUsageHighlightingTest()

  @Test
  fun testClassFromHostBinding() = angular.doUsageHighlightingTest()

  @Test
  fun testClassFromHostBindingAttribute() = angular.doUsageHighlightingTest()

  @Test
  fun testClassFromHostBindingDecorator() = angular.doUsageHighlightingTest()

  @Test
  fun testClassFromHtmlAttribute() = angular.doUsageHighlightingTest()

  @Test
  fun testClassFromNgClassBinding() = angular.doUsageHighlightingTest()
}