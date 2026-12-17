// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.refactoring

import com.intellij.lang.javascript.formatter.JSCodeStyleSettings
import com.intellij.lang.typescript.formatter.TypeScriptCodeStyleSettings
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.ui.TestDialog
import com.intellij.psi.codeStyle.CodeStyleSettings
import com.intellij.psi.css.CssBundle
import com.intellij.testFramework.junit5.TestApplication
import org.angular2.Angular2Fixture
import org.angular2.Angular2TestModule
import org.angular2.TestServiceKinds
import org.angular2.TypeScriptServiceKind
import org.angular2.TypeScriptServiceKind.None
import org.angular2.TypeScriptServiceKind.TsGoProxy
import org.angular2.TypeScriptServiceKind.TsKotlin
import org.angular2.TypeScriptServiceKind.TsKotlinLs
import org.angular2.angular2Fixture
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

@TestApplication
@TestServiceKinds(None, TsKotlin, TsKotlinLs, TsGoProxy)
class Angular2RenameTest(serviceKind: TypeScriptServiceKind) {

  private val angular: Angular2Fixture by angular2Fixture("refactoring/rename", serviceKind)

  @Test
  fun testRenameComponentFromStringUsage() =
    angular.doSymbolRenameTest("test.component.ts", "newName", searchCommentsAndText = true)

  @Test
  fun testComponentFieldFromTemplate() =
    angular.doSymbolRenameTest("test.component.html", "newName")

  @Test
  fun testI18nAttribute() =
    angular.doSymbolRenameTest("directive.ts", "new-name")

  @Test
  fun testLocalInTemplate() =
    angular.doSymbolRenameTest("test.component.html", "newName")

  @Test
  fun testReferenceFromTS() =
    angular.doSymbolRenameTest("test.component.ts", "newReference")

  @Test
  fun testReferenceFromHTML() =
    angular.doSymbolRenameTest("test.component.html", "newReference")

  @Test
  fun testReferenceFromTSNoStrings() =
    angular.doSymbolRenameTest("test.component.ts", "newReference")

  @Test
  fun testReferenceFromHTMLNoStrings() =
    angular.doSymbolRenameTest("test.component.html", "newReference")

  @Test
  fun testPipeFromHTML() =
    angular.doSymbolRenameTest("test.component.html", "bar", searchCommentsAndText = true)

  @Test
  fun testPipeFromHTMLNoStrings() =
    angular.doSymbolRenameTest("test.component.html", "bar")

  @Test
  fun testPipeFromTS() =
    angular.doSymbolRenameTest("foo.pipe.ts", "bar", searchCommentsAndText = true)

  @Test
  fun testPipeFromTS2() =
    angular.doSymbolRenameTest("foo.pipe.ts", "bar", searchCommentsAndText = true)

  @Test
  fun testPipeFromTS2NoStrings() =
    angular.doSymbolRenameTest("foo.pipe.ts", "bar")

  @Test
  fun testComponentWithRelatedFiles() =
    angular.withTempCodeStyleSettings { t: CodeStyleSettings ->
      t.getCustomSettings(TypeScriptCodeStyleSettings::class.java).FILE_NAME_STYLE = JSCodeStyleSettings.JSFileNameStyle.PASCAL_CASE
      angular.doSymbolRenameTest("foo-bar.component.ts", "NewNameComponent", testDialog = TestDialog.OK)
    }

  @Test
  fun testComponentFile() =
    angular.doFileRenameTest("new-name.component.ts", "foo-bar.component.ts", testDialog = TestDialog.OK)

  @Test
  fun testComponentToNonComponentName() =
    angular.doSymbolRenameTest("foo-bar.component.ts", "NewNameSomething", testDialog = TestDialog.OK)

  @Test
  fun testModuleToNameWithoutPrefix() =
    angular.doSymbolRenameTest("foo.module.ts", "Module", testDialog = TestDialog.OK)

  @Test
  fun testComponentWithoutTypeSuffix() =
    angular.doSymbolRenameTest("filter-menu.ts", "FilterMenuPanel", testDialog = TestDialog.OK)

  @Test
  fun testComponentFileWithoutTypeSuffix() =
    angular.doFileRenameTest("filter-menu-panel.ts", "filter-menu.ts", testDialog = TestDialog.OK)

  @Test
  fun testComponentWithCustomTypeSuffix() =
    angular.doSymbolRenameTest("home.page.ts", "ProfilePage", testDialog = TestDialog.OK)

  @Test
  fun testServiceWithTypeSuffix() =
    angular.doSymbolRenameTest("user-data.service.ts", "UserStoreService", testDialog = TestDialog.OK)

  @Test
  fun testDirectiveWithoutTypeSuffix() =
    angular.doSymbolRenameTest("highlight.ts", "Emphasis", testDialog = TestDialog.OK)

  @Test
  fun testComponentFolder() =
    angular.doSymbolRenameTest("src/app/filter-menu/filter-menu.ts", "FilterMenuPanel", testDialog = TestDialog.OK)

  @Test
  fun testComponentFolderFromFileRename() =
    angular.doFileRenameTest("filter-menu-panel.ts", "src/app/filter-menu/filter-menu.ts", testDialog = TestDialog.OK)

  @Test
  fun testComponentFolderWithTypeSuffix() =
    angular.doSymbolRenameTest("src/app/user-list/user-list.component.ts", "UserCardComponent", testDialog = TestDialog.OK)

  @Test
  fun testComponentFolderWithOtherName() =
    angular.doSymbolRenameTest("src/app/widgets/filter-menu.ts", "FilterMenuPanel", testDialog = TestDialog.OK)

  @Test
  fun testModuleFolderWithHyphenSeparator() =
    angular.doSymbolRenameTest("src/app/shared/shared-module.ts", "CommonUiModule", testDialog = TestDialog.OK)

  @Test
  fun testComponentFolderFromFileRenameWithType() =
    angular.doFileRenameTest("filter-menu.component.ts", "src/app/filter-menu/filter-menu.ts", testDialog = TestDialog.OK)

  @Test
  fun testServiceFolderNotRenamed() =
    angular.doSymbolRenameTest("src/app/auth/auth.service.ts", "SessionService", testDialog = TestDialog.OK)

  @Test
  fun testComponentFolderWithPackageJson() =
    angular.doSymbolRenameTest("libs/user-card/user-card.ts", "ProfileCard", testDialog = TestDialog.OK)

  @Test
  fun testRootComponentKeepsSourceFolder() =
    angular.doSymbolRenameTest("src/app/app.ts", "Root", testDialog = TestDialog.OK)

  @Test
  fun testPipeWithHyphenSeparator() =
    angular.doSymbolRenameTest("date-format-pipe.ts", "timeFormat")

  @Test
  fun testPipeWithDotSeparator() =
    angular.doSymbolRenameTest("date-format.pipe.ts", "timeFormat")

  @Test
  fun testComponentSelector() =
    angular.doSymbolRenameTest("user-profile.ts", "UserCard", testDialog = TestDialog.OK)

  @Test
  fun testComponentSelectorFromFileRename() =
    angular.doFileRenameTest("user-card.ts", "user-profile.ts", searchCommentsAndText = false, testDialog = TestDialog.OK,
                             dirName = "componentSelector")

  @Test
  fun testComponentSelectorAsksOnce() {
    val questions = mutableListOf<String>()
    angular.doSymbolRenameTest("user-profile.ts", "UserCard", dirName = "componentSelector", testDialog = { message ->
      questions.add(message)
      Messages.YES
    })
    assertThat(questions).hasSize(2)
  }

  @Test
  fun testComponentSelectorUsedByOtherComponent() =
    angular.doSymbolRenameTest("UserCard", dir = false, testDialog = TestDialog.OK)

  @Test
  fun testComponentSelectorInStrings() =
    angular.doSymbolRenameTest("user-profile.ts", "UserCard", searchCommentsAndText = true, testDialog = TestDialog.OK)

  @Test
  fun testComponentSelectorNotRenamed() =
    angular.doSymbolRenameTest("UserCard", dir = false, testDialog = TestDialog.NO)

  @Test
  fun testDirectiveSelector() =
    angular.doSymbolRenameTest("highlight.directive.ts", "EmphasisDirective", testDialog = TestDialog.OK)

  @Test
  fun testDirectiveSelectorSameAsInput() =
    angular.doSymbolRenameTest("EmphasisDirective", dir = false, testDialog = TestDialog.OK)

  @Test
  fun testInjectionReparse() =
    angular.doSymbolRenameTest("foo.component.html", "product", testDialog = TestDialog.OK)

  @Test
  fun testNgContentSelector() =
    angular.doSymbolRenameTest("slots.component.ts", "new-tag")

  @Test
  fun testDirectiveTag() =
    angular.doSymbolRenameTest("tag.html", "foo-bar2")

  @Test
  fun testDirectiveTagNormalized() =
    angular.doSymbolRenameTest("tag.html", "fooBar2")

  @Test
  fun testDirectiveAttribute() =
    angular.doSymbolRenameTest("attribute2.html", "foo-bar2")

  @Test
  fun testDirectiveAttributeNormalized() =
    angular.doSymbolRenameTest("attribute2.html", "fooBar2")

  @Test
  fun testDirectiveBinding() =
    angular.doSymbolRenameTest("binding.html", "model2")

  @Test
  fun testDirective() =
    angular.doSymbolRenameTest("directive2.ts", "foo-bar2")

  @Test
  fun testDirectiveEventHandler() =
    angular.doSymbolRenameTest("event.html", "complete2")

  @Test
  fun testExportAs() =
    angular.doSymbolRenameTest("directives/bold.directive.ts", "bolder")

  @Test
  fun testExportAsFromUsage() =
    angular.doSymbolRenameTest("app.component.html", "bolder")

  @Test
  fun testDirectiveInputFieldDecoratorObject() = angular.doSymbolRenameTest("newInput", dir = false)

  @Test
  fun testDirectiveInputMappedObject() = angular.doSymbolRenameTest("newInput", dir = false)

  @Test
  fun testDirectiveInputMappedObjectFromUsage() = angular.doSymbolRenameTest("newInput", dir = false)

  @Test
  fun testDirectiveInputForwardedString() = angular.doSymbolRenameTest("newInput", dir = false)

  @Test
  fun testDirectiveInputMappedStringNoField() = angular.doSymbolRenameTest("newInput", dir = false)

  @Test
  fun testHostDirectiveInputForwarded() = angular.doSymbolRenameTest("newInput", dir = false)

  @Test
  fun testHostDirectiveInputForwardedFromUsage() = angular.doSymbolRenameTest("newInput", dir = false)

  @Test
  fun testHostDirectiveInputMappedSource() = angular.doSymbolRenameTest("newInput", dir = false)

  @Test
  fun testHostDirectiveInputMappedTarget() = angular.doSymbolRenameTest("newInput", dir = false)

  @Test
  fun testHostDirectiveInputMappedTargetBadSource() = angular.doSymbolRenameTest("newInput", dir = false)

  @Test
  fun testHostDirectiveOneTimeBinding() = angular.doSymbolRenameTest("newInput", dir = false)

  @Test
  fun testHostDirectiveOutputForwarded() = angular.doSymbolRenameTest("newOutput", dir = false)

  @Test
  fun testHostDirectiveOutputMappedSource() = angular.doSymbolRenameTest("newOutput", dir = false)

  @Test
  fun testHostDirectiveOutputMappedSourceFromUsage() = angular.doSymbolRenameTest("newOutput", dir = false)

  @Test
  fun testHostDirectiveOutputMappedTarget() = angular.doSymbolRenameTest("newOutput", dir = false)

  @Test
  fun testHostDirectiveOutputMappedTargetFromUsage() = angular.doSymbolRenameTest("newOutput", dir = false)

  @Test
  fun testHostDirectiveOutputWithJsTextRefToFilterOut() =
    angular.doSymbolRename("data-source.directive.ts", "newOutput", Angular2TestModule.ANGULAR_CORE_15_1_5)

  @Test
  fun testStructuralDirectiveWithNgTemplateSelector1() =
    angular.doSymbolRenameTest("appFoo", dir = false)

  @Test
  fun testStructuralDirectiveWithNgTemplateSelector2() =
    angular.doSymbolRenameTest("appFoo", dir = false)

  @Test
  fun testSignalInputFromDeclaration() =
    angular.doSymbolRenameTest("newInput", dir = false)

  @Test
  fun testSignalInputFromUsage() =
    angular.doSymbolRenameTest("newInput", dir = false)

  @Test
  fun testSignalInputRequiredFromDeclaration() =
    angular.doSymbolRenameTest("newInput", dir = false)

  @Test
  fun testSignalInputAliasedFromDeclaration() =
    angular.doSymbolRenameTest("newAliasedInput", dir = false)

  @Test
  fun testSignalInputAliasedFromUsage() =
    angular.doSymbolRenameTest("newAliasedInput", dir = false)

  @Test
  fun testSignalInputAliasedRequiredFromDeclaration() =
    angular.doSymbolRenameTest("newAliasedInput", dir = false)

  @Test
  fun testSignalInputAliasedRequiredFromUsage() =
    angular.doSymbolRenameTest("newAliasedInput", dir = false)

  @Test
  fun testSignalOutputFromDeclaration() =
    angular.doSymbolRenameTest("newOutput", dir = false)

  @Test
  fun testSignalOutputFromUsage() =
    angular.doSymbolRenameTest("newOutput", dir = false)

  @Test
  fun testSignalOutputAliasedFromDeclaration() =
    angular.doSymbolRenameTest("newAliasedOutput", dir = false)

  @Test
  fun testSignalOutputAliasedFromUsage() =
    angular.doSymbolRenameTest("newAliasedOutput", dir = false)

  @Test
  fun testSignalOutputFromObservableFromDeclaration() =
    angular.doSymbolRenameTest("newOutput", dir = false)

  @Test
  fun testSignalOutputFromObservableFromUsage() =
    angular.doSymbolRenameTest("newOutput", dir = false)

  @Test
  fun testSignalOutputFromObservableAliasedFromDeclaration() =
    angular.doSymbolRenameTest("newAliasedOutput", dir = false)

  @Test
  fun testSignalOutputFromObservableAliasedFromUsage() =
    angular.doSymbolRenameTest("newAliasedOutput", dir = false)

  @Test
  fun testSignalModelFromDeclaration() =
    angular.doSymbolRenameTest("newModel", dir = false)

  @Test
  fun testSignalModelRequiredFromDeclaration() =
    angular.doSymbolRenameTest("newModel", dir = false)

  @Test
  fun testSignalModelFromUsage1() =
    angular.doSymbolRenameTest("newModel", dir = false)

  @Test
  fun testSignalModelFromUsage2() =
    angular.doSymbolRenameTest("newModel", dir = false)

  @Test
  fun testSignalModelFromUsage3() =
    angular.doSymbolRenameTest("newModel", dir = false)

  @Test
  fun testSignalModelAliasedFromDeclaration() =
    angular.doSymbolRenameTest("newAliasedModel", dir = false)

  @Test
  fun testSignalModelAliasedFromUsage1() =
    angular.doSymbolRenameTest("newAliasedModel", dir = false)

  @Test
  fun testSignalModelAliasedFromUsage2() =
    angular.doSymbolRenameTest("newAliasedModel", dir = false)

  @Test
  fun testSignalModelAliasedFromUsage3() =
    angular.doSymbolRenameTest("newAliasedModel", dir = false)

  @Test
  fun testSignalModelAliasedRequiredFromUsage() =
    angular.doSymbolRenameTest("newAliasedModel", dir = false)

  @Test
  fun testInputAndSelectorFromSelector() =
    angular.doSymbolRenameTest("my-foo", dir = false)

  @Test
  fun testInputAndSelectorFromInput() =
    angular.doSymbolRenameTest("my-foo", dir = false)

  @Test
  fun testInputAndSelectorFromUsage() =
    angular.doSymbolRenameTest("my-foo", dir = false)

  @Test
  fun testViewChildrenDecoratorHtml() =
    angular.doSymbolRenameTest("viewChildrenDecoratorHtml.html", "myFoo", dir = true)

  @Test
  fun testViewChildDecorator() =
    angular.doSymbolRenameTest("myFoo", dir = false)

  // TODO - requires renaming several symbols at once
  fun _testViewChildrenDecorator() =
    angular.doSymbolRenameTest("my-foo", dir = false)

  @Test
  fun testTemplateBindingKeyFromFieldSameFileExternalTemplate() =
    angular.doSymbolRenameTest("appClicksFoo", dir = true)

  @Test
  fun testTemplateBindingKeyFromFieldSameFileInlineTemplate() =
    angular.doSymbolRenameTest("appClicksFoo", dir = false)

  @Test
  fun testTemplateBindingKeyFromFieldDifferentFile() =
    angular.doSymbolRenameTest("appClicksFoo", dir = true)

  @Test
  fun testTemplateBindingKeyFromTemplateBindingSameFileExternalTemplate() =
    angular.doSymbolRenameTest("appClicksFoo", dir = true, extension = "html")

  @Test
  fun testTemplateBindingKeyFromTemplateBindingSameFileInlineTemplate() =
    angular.doSymbolRenameTest("appClicksFoo", dir = false)

  @Test
  fun testTemplateBindingKeyFromInputBindingSameFileExternalTemplate() =
    angular.doSymbolRenameTest("appClicksFoo", dir = true, extension = "html")

  @Test
  fun testTemplateBindingKeyFromInputBindingSameFileInlineTemplate() =
    angular.doSymbolRenameTest("appClicksFoo", dir = false)

  @Test
  fun testTemplateBindingKeyFromTemplateBindingDifferentFile() =
    angular.doSymbolRenameTest("component.ts", "appClicksFoo", dir = true)

  @Test
  fun testTemplateBindingKeyFromLiteralSameFileInlineTemplate() =
    angular.doSymbolRenameTest("appClicksFoo", dir = false)

  @Test
  fun testTemplateBindingKeyFromInputMappingSameFileInlineTemplate() =
    angular.doSymbolRenameTest("appClicksFoo", dir = false)

  @Test
  fun testHostAttributeToken() =
    angular.doSymbolRenameTest("test", dir = false)

  @Test
  fun testConstructorAttribute() =
    angular.doSymbolRenameTest("test", dir = false)

  @Test
  fun testCssCustomProperty() =
    angular.doSymbolRenameTest("--foo", dir = false)

  @Test
  fun testCssCustomPropertyWrongName() {
    assertThatThrownBy { angular.doSymbolRenameTest("cssCustomProperty.ts", "foo", dir = false) }
      .isInstanceOf(IllegalArgumentException::class.java)
      .hasMessageContaining(CssBundle.message("css.rename.custom-property.error.must-start-with-two-dashes"))
  }

  @Test
  fun testCssCustomPropertyEmptyName() {
    assertThatThrownBy { angular.doSymbolRenameTest("cssCustomProperty.ts", "--", dir = false) }
      .isInstanceOf(IllegalArgumentException::class.java)
      .hasMessageContaining(CssBundle.message("css.rename.custom-property.error..must-not-be-empty"))
  }

  @Test
  fun testCssCustomPropertyFromCss() =
    angular.doSymbolRenameTest("test.css", "--foo", dir = true)

  @Test
  fun testCssCustomPropertyFromCssHostBinding() =
    angular.doSymbolRenameTest("cssCustomProperty.ts", "--foo", dir = true)

  @Test
  fun testNewAngularAnimationBindings() =
    angular.doSymbolRename("newName", Angular2TestModule.ANGULAR_CORE_20_2_2, dir = false)

  @Test
  fun testArrowFunctionParamInterpolationInlineFromDefinition() =
    angular.doSymbolRenameTest("newName", dir = false)

  @Test
  fun testArrowFunctionParamInterpolationInlineFromUsage() =
    angular.doSymbolRenameTest("newName", dir = false)

  @Test
  fun testArrowFunctionParamInterpolationExternalFromDefinition() =
    angular.doSymbolRenameTest("template.html", "newName", dir = true)

  @Test
  fun testArrowFunctionParamInterpolationExternalFromUsage() =
    angular.doSymbolRenameTest("template.html", "newName", dir = true)

  @Test
  fun testArrowFunctionParamHostBindingFromDefinition() =
    angular.doSymbolRenameTest("newName", dir = false)

  @Test
  fun testArrowFunctionParamHostBindingFromUsage() =
    angular.doSymbolRenameTest("newName", dir = false)

  @Test
  fun testArrowFunctionParamLetBlockFromDefinition() =
    angular.doSymbolRenameTest("newName", dir = false)

  @Test
  fun testArrowFunctionParamLetBlockFromUsage() =
    angular.doSymbolRenameTest("newName", dir = false)

}
