package org.angular2.library.forms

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
class Angular2FormsCodeCompletionTest(serviceKind: TypeScriptServiceKind) {

  private val angular: Angular2Fixture by angular2Fixture("library/forms/completion", serviceKind)

  @Test
  fun testNestedFormGroupControlAttribute() =
    angular.doLookupTest(Angular2TestModule.ANGULAR_FORMS_17_3_0, Angular2TestModule.ANGULAR_CORE_17_3_0, locations = listOf(
      "formGroupName=\"<caret>name\"",
      "formControlName=\"<caret>email\"",
      "formControlName=\"<caret>first\"",
      "formGroupName=\"<caret>foo\"",
      "formControlName=\"<caret>bar\"",
      "formControlName=\"<caret>baz\"",
    ))

  @Test
  fun testNestedFormGroupGetLiteral() =
    angular.doLookupTest(Angular2TestModule.ANGULAR_FORMS_17_3_0, Angular2TestModule.ANGULAR_CORE_17_3_0, locations = listOf(
      "get('<caret>name')",
      "get('name.<caret>first')",
      "get('name.first<caret>')",
      "get('name.first<caret>.')",
      "get('name.first.<caret>')",
      "get('name.foo.<caret>bar')",
      "get('email.<caret>')",
      "get('foo.<caret>')",
    ))

  @Test
  fun testNestedFormGroupGetArrayLiteral() =
    angular.doLookupTest(Angular2TestModule.ANGULAR_FORMS_17_3_0, Angular2TestModule.ANGULAR_CORE_17_3_0, locations = listOf(
      "get(['<caret>name', 'foo', 'bar'])",
      "get(['name', '<caret>foo', 'bar'])",
      "get(['name', 'foo', '<caret>bar'])",
      "get(['email', '<caret>first'])",
      "get(['foo', '<caret>first'])",
    ))

  @Test
  fun testNestedFormArrayControlAttribute() =
    angular.doLookupTest(Angular2TestModule.ANGULAR_FORMS_17_3_0, Angular2TestModule.ANGULAR_CORE_17_3_0, locations = listOf(
      "formArrayName=\"<caret>first\"",
      "formControlName=\"<caret>12\"",
      "formGroupName=\"<caret>group\"",
      "formArrayName=\"<caret>members\"",
      "formControlName=\"<caret>23\"",
    ))

  @Test
  fun testNestedFormArrayGetArrayLiteral() =
    angular.doLookupTest(Angular2TestModule.ANGULAR_FORMS_17_3_0, Angular2TestModule.ANGULAR_CORE_17_3_0, locations = listOf(
      "get(['<caret>first', '12'])",
      "get(['first', '<caret>12'])",
      "get(['group', '<caret>members', '12'])",
      "get(['group', 'members', '<caret>12'])",
    ))

  @Test
  fun testNestedFormArrayGetLiteral() =
    angular.doLookupTest(Angular2TestModule.ANGULAR_FORMS_17_3_0, Angular2TestModule.ANGULAR_CORE_17_3_0, locations = listOf(
      "get('<caret>first.12')",
      "get('first.<caret>12')",
      "get('group.<caret>members.12')",
      "get('group.members.<caret>12')",
    ))

  @Test
  fun testFormBuilderInFieldInitializer() =
    angular.doLookupTest(Angular2TestModule.ANGULAR_FORMS_17_3_0, Angular2TestModule.ANGULAR_CORE_17_3_0, locations = listOf(
      "get(\"<caret>name.more.foo\")",
      "get(\"name.<caret>more.foo\")",
      "get(\"name.more.<caret>foo\")",
      "get([\"name\", \"more\", \"<caret>foo\"])",
      "formGroupName=\"<caret>more\"",
    ))

  @Test
  fun testFormBuilderInConstructor() =
    angular.doLookupTest(Angular2TestModule.ANGULAR_FORMS_17_3_0, Angular2TestModule.ANGULAR_CORE_17_3_0, locations = listOf(
      "get(\"<caret>name.more.foo\")",
      "get(\"name.<caret>more.foo\")",
      "get(\"name.more.<caret>foo\")",
      "get([\"name\", \"more\", \"<caret>foo\"])",
      "formGroupName=\"<caret>more\"",
    ))
}