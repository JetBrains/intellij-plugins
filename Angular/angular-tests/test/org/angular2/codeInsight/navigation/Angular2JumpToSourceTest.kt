package org.angular2.codeInsight.navigation

import com.intellij.testFramework.junit5.TestApplication
import org.angular2.Angular2Fixture
import org.angular2.Angular2TestModule
import org.angular2.TestServiceKinds
import org.angular2.TypeScriptServiceKind
import org.angular2.TypeScriptServiceKind.TsGoProxy
import org.angular2.TypeScriptServiceKind.TsKotlin
import org.angular2.TypeScriptServiceKind.TsKotlinLs
import org.angular2.TypeScriptServiceKind.TsNode
import org.angular2.angular2Fixture
import org.junit.jupiter.api.Test

@TestApplication
@TestServiceKinds(TsNode, TsKotlin, TsKotlinLs, TsGoProxy)
class Angular2JumpToSourceTest(serviceKind: TypeScriptServiceKind) {

  private val angular: Angular2Fixture by angular2Fixture("navigation/jumpToSource/", serviceKind)

  @Test
  fun testDirectiveInput() =
    angular.doJumpToSourceTest(
      "<caret>test = input<string>(\"\")",
      Angular2TestModule.ANGULAR_CORE_20_1_4,
      expectedFileName = "app.component.ts",
      configureFileName = "app.component.html",
      dir = true,
    )

  @Test
  fun testElementSelector() =
    angular.doJumpToSourceTest(
      "selector: '<caret>app-root'",
      Angular2TestModule.ANGULAR_CORE_20_1_4,
      expectedFileName = "app.component.ts",
      configureFileName = "app.component.html",
      dir = true,
    )

  @Test
  fun testJsReference() =
    angular.doJumpToSourceTest(
      "<caret>test = input<string>(\"\")",
      Angular2TestModule.ANGULAR_CORE_20_1_4,
      expectedFileName = "app.component.ts",
      configureFileName = "app.component.html",
      dir = true,
    )
}