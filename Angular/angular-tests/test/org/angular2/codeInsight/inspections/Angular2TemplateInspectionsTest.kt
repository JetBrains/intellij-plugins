// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.inspections

import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.htmlInspections.HtmlUnknownAttributeInspection
import com.intellij.codeInspection.htmlInspections.HtmlUnknownBooleanAttributeInspection
import com.intellij.codeInspection.htmlInspections.HtmlUnknownTagInspection
import com.intellij.lang.javascript.JavaScriptBundle
import com.intellij.lang.typescript.inspections.TypeScriptExplicitMemberTypeInspection
import com.intellij.lang.typescript.inspections.TypeScriptUnresolvedReferenceInspection
import com.intellij.polySymbols.testFramework.PolySymbolsTestConfigurator
import com.intellij.polySymbols.testFramework.moveToOffsetBySignature
import com.intellij.testFramework.junit5.TestApplication
import org.angular2.Angular2Fixture
import org.angular2.Angular2TestModule
import org.angular2.Angular2TestModule.ANGULAR_COMMON_16_2_8
import org.angular2.Angular2TestModule.ANGULAR_CORE_13_3_5
import org.angular2.Angular2TestModule.ANGULAR_CORE_16_2_8
import org.angular2.Angular2TestModule.ANGULAR_CORE_17_3_0
import org.angular2.Angular2TestModule.ANGULAR_CORE_18_2_1
import org.angular2.Angular2TestModule.ANGULAR_CORE_20_1_4
import org.angular2.Angular2TestModule.ANGULAR_CORE_21_2_0
import org.angular2.Angular2TestModule.ANGULAR_CORE_22_2_2
import org.angular2.Angular2TestModule.ANGULAR_CORE_8_2_14
import org.angular2.Angular2TestModule.Companion.configureDependencies
import org.angular2.Angular2TestModule.TS_LIB
import org.angular2.Angular2TsConfigFile
import org.angular2.TestServiceKinds
import org.angular2.TypeScriptServiceKind
import org.angular2.TypeScriptServiceKind.TsGoProxy
import org.angular2.TypeScriptServiceKind.TsKotlin
import org.angular2.TypeScriptServiceKind.TsKotlinLs
import org.angular2.TypeScriptServiceKind.TsNode
import org.angular2.angular2Fixture
import org.angular2.inspections.AngularAmbiguousComponentTagInspection
import org.angular2.inspections.AngularDeferBlockOnTriggerInspection
import org.angular2.inspections.AngularInaccessibleSymbolInspection
import org.angular2.inspections.AngularIncorrectBlockUsageInspection
import org.angular2.inspections.AngularInsecureBindingToEventInspection
import org.angular2.inspections.AngularInvalidAnimationTriggerAssignmentInspection
import org.angular2.inspections.AngularInvalidI18nAttributeInspection
import org.angular2.inspections.AngularInvalidSelectorInspection
import org.angular2.inspections.AngularInvalidTemplateReferenceVariableInspection
import org.angular2.inspections.AngularMisconfiguredDeferTriggerInspection
import org.angular2.inspections.AngularMissingEventHandlerInspection
import org.angular2.inspections.AngularMissingRequiredDirectiveInputBindingInspection
import org.angular2.inspections.AngularMultipleStructuralDirectivesInspection
import org.angular2.inspections.AngularNonEmptyNgContentInspection
import org.angular2.inspections.AngularUncalledSignalLengthPropertyAccessInspection
import org.angular2.inspections.AngularUndefinedBindingInspection
import org.angular2.inspections.AngularUndefinedTagInspection
import org.angular2.inspections.AngularUnsupportedSyntaxInspection
import org.angular2.lang.Angular2Bundle
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/**
 * @see Angular2TsInspectionsTest
 *
 * @see Angular2DecoratorInspectionsTest
 */
@TestApplication
@TestServiceKinds(TsNode, TsKotlin, TsKotlinLs, TsGoProxy)
class Angular2TemplateInspectionsTest(serviceKind: TypeScriptServiceKind) {

  private val angular: Angular2Fixture by angular2Fixture("inspections/template", serviceKind)

  @Test
  fun testEmptyEventBinding1() {
    doTest(1, "onc<caret>lick", "Add attribute value", AngularMissingEventHandlerInspection::class.java,
           "empty-event-binding.html")
  }

  @Test
  fun testEmptyEventBinding2() {
    doTest(2, "on<caret>tap", "Add attribute value", AngularMissingEventHandlerInspection::class.java,
           "empty-event-binding.html")
  }

  @Test
  fun testBindingToEvent1() {
    doTest(1, "[on<caret>foo]", "Bind to event (foo)", AngularInsecureBindingToEventInspection::class.java,
           "binding-to-event.html", "component.ts")
  }

  @Test
  fun testBindingToEvent2() {
    doTest(2, "[on<caret>foo]", "Remove attribute [onfoo]", AngularInsecureBindingToEventInspection::class.java,
           "binding-to-event.html", "component.ts")
  }

  @Test
  fun testBindingToEvent3() {
    doTest(3, "[attr.on<caret>Foo]", "Bind to event (Foo)", AngularInsecureBindingToEventInspection::class.java,
           "binding-to-event.html", "component.ts")
  }

  @Test
  fun testNonEmptyNgContent() {
    doTest(1, "ff<caret>f", "Remove content",
           inspections = listOf(AngularNonEmptyNgContentInspection::class.java),
           dependencies = listOf(ANGULAR_CORE_17_3_0),
           files = listOf("non-empty-ng-content.html"))
  }

  @Test
  fun testNonEmptyNgContentNg18() {
    doTest(inspections = listOf(AngularNonEmptyNgContentInspection::class.java),
           dependencies = listOf(ANGULAR_CORE_18_2_1),
           files = listOf("non-empty-ng-content-ng18.html"))
  }

  @Test
  fun testMultipleTemplateBindings() {
    doTest(1, "*some<caret>thing", "Remove attribute *something", AngularMultipleStructuralDirectivesInspection::class.java,
           "multiple-template-bindings.html")
  }

  @Test
  fun testAnimationTriggerAssignment1() {
    doTest(1, "@trigger=\"<caret>foo", "Bind to property [@trigger]", AngularInvalidAnimationTriggerAssignmentInspection::class.java,
           "animation-trigger-assignment.html")
  }

  @Test
  fun testAnimationTriggerAssignment2() {
    doTest(2, "@trigger=\"<caret>foo", "Remove attribute value", AngularInvalidAnimationTriggerAssignmentInspection::class.java,
           "animation-trigger-assignment.html")
  }

  @Test
  fun testTemplateReferenceVariable() {
    doTest(1, "#abc=\"fo<caret>o\"", "Remove attribute #abc", AngularInvalidTemplateReferenceVariableInspection::class.java,
           "template-reference-variable.html", "component.ts")
  }

  @Test
  fun testTemplateReferenceVariableWithModule() {
    doTest(1, "#abc=\"fo<caret>o\"", "Remove attribute #abc", AngularInvalidTemplateReferenceVariableInspection::class.java,
           "template-reference-variable-with-module.html", "component.ts", "template-reference-variable-module.ts", "forms.d.ts")
  }

  @Test
  fun testMatchingComponents() {
    doTest(AngularAmbiguousComponentTagInspection::class.java,
           "matching-components.html", "component.ts")
  }

  @Test
  fun testMatchingComponentsWithModule() {
    doTest(AngularAmbiguousComponentTagInspection::class.java,
           "matching-components-with-module.html", "component.ts", "matching-components-module.ts")
  }

  @Test
  fun testBindings() {
    doTest(inspections = listOf(AngularUndefinedBindingInspection::class.java, HtmlUnknownAttributeInspection::class.java),
           files = listOf("bindings.html", "component.ts"))
  }

  @Test
  fun testBindingsWithModule() {
    doTest(inspections = listOf(AngularUndefinedBindingInspection::class.java, HtmlUnknownAttributeInspection::class.java),
           files = listOf("bindings-with-module.html", "component.ts", "bindings-module.ts"))
  }

  @Test
  fun testTags() {
    doTest(inspections = listOf(AngularUndefinedTagInspection::class.java, HtmlUnknownTagInspection::class.java),
           files = listOf("tags.html", "component.ts"))
  }

  @Test
  fun testTagsWithModule() {
    doTest(inspections = listOf(AngularUndefinedTagInspection::class.java, HtmlUnknownTagInspection::class.java),
           files = listOf("tags-with-module.html", "component.ts", "tags-module.ts"))
  }

  @Test
  fun testStandaloneDeclarables() {
    doTest(inspections = listOf(TypeScriptUnresolvedReferenceInspection::class.java, HtmlUnknownTagInspection::class.java,
                                HtmlUnknownAttributeInspection::class.java, AngularUndefinedTagInspection::class.java,
                                AngularUndefinedBindingInspection::class.java),
           files = listOf("standalone-declarables.html", "standalone-declarables.ts", "component.ts"))
  }

  @Test
  fun testStandaloneDeclarablesInClassic() {
    doTest(inspections = listOf(TypeScriptUnresolvedReferenceInspection::class.java, HtmlUnknownTagInspection::class.java,
                                HtmlUnknownAttributeInspection::class.java, AngularUndefinedTagInspection::class.java,
                                AngularUndefinedBindingInspection::class.java),
           files = listOf("standalone-declarables-in-classic.html", "standalone-declarables-in-classic.ts", "component.ts"))
  }

  @Test
  fun testNgContentSelector() {
    doTest(AngularInvalidSelectorInspection::class.java,
           "ng-content-selector.html")
  }

  @Test
  fun testI18n1() {
    doTest(1, "i18n<caret>-\n", "Rename attribute to 'i18n-bar'", AngularInvalidI18nAttributeInspection::class.java,
           "i18n.html")
  }

  @Test
  fun testI18n2() {
    doTest(2, "i18n-<caret>boo", "Create 'boo' attribute", AngularInvalidI18nAttributeInspection::class.java,
           "i18n.html")
  }

  @Test
  fun testI18n3() {
    doTest(3, "i18n-<caret>b:boo", "Rename attribute to 'i18n-c:boo'", AngularInvalidI18nAttributeInspection::class.java,
           "i18n.html")
  }

  @Test
  fun testHammerJS() {
    doTest(inspections = listOf(AngularUndefinedBindingInspection::class.java, HtmlUnknownAttributeInspection::class.java),
           files = listOf("hammerJs.html"))
  }

  @Test
  fun testMissingRequiredInputBinding1() {
    doTest(1, "<ng-<caret>template", "Create '[ngForOf]' attribute",
           inspections = listOf(AngularMissingRequiredDirectiveInputBindingInspection::class.java,
                                HtmlUnknownBooleanAttributeInspection::class.java),
           dependencies = listOf(ANGULAR_CORE_16_2_8, ANGULAR_COMMON_16_2_8),
           files = listOf("missing-required-directive-input-bindings.html",
                          "missing-required-directive-input-bindings-module.ts",
                          "foo-bar.directive.ts"))
  }

  @Test
  fun testMissingRequiredInputBinding2() {
    doTest(2, "<d<caret>iv appFooBar>", "Create '[appFooBar2]' attribute",
           inspections = listOf(AngularMissingRequiredDirectiveInputBindingInspection::class.java,
                                HtmlUnknownBooleanAttributeInspection::class.java),
           dependencies = listOf(ANGULAR_CORE_16_2_8, ANGULAR_COMMON_16_2_8),
           files = listOf("missing-required-directive-input-bindings.html",
                          "missing-required-directive-input-bindings-module.ts",
                          "foo-bar.directive.ts"))
  }

  @Test
  fun testMissingRequiredInputBinding3() {
    angular.fixture.enableInspections(HtmlUnknownBooleanAttributeInspection::class.java)
    doTest(3, "<d<caret>iv appFooBar=\"foo\"", "Create 'appFooBar2' attribute",
           inspections = listOf(AngularMissingRequiredDirectiveInputBindingInspection::class.java,
                                HtmlUnknownBooleanAttributeInspection::class.java),
           dependencies = listOf(ANGULAR_CORE_16_2_8, ANGULAR_COMMON_16_2_8),
           files = listOf("missing-required-directive-input-bindings.html",
                          "missing-required-directive-input-bindings-module.ts",
                          "foo-bar.directive.ts"))
  }

  @Test
  fun testTypeScriptSpecifyTypeNoFix() {
    doTestNoFix("no-specify-type-variable.html",
                TypeScriptExplicitMemberTypeInspection::class.java,
                JavaScriptBundle.message("typescript.specify.type.explicitly"))
  }

  @Test
  fun testTypeScriptSpecifyTypeNoFixNgFor() {
    doTestNoFix("no-specify-type-variable-ng-for.html",
                TypeScriptExplicitMemberTypeInspection::class.java,
                JavaScriptBundle.message("typescript.specify.type.explicitly"))
  }

  @Test
  fun testTypeScriptNoIntroduceVariable() {
    doTestNoFix("no-introduce-variable.html",
                null,
                JavaScriptBundle.message("javascript.introduce.variable.title.local"))
  }

  @Test
  fun testInaccessibleSymbolHtmlAot() {
    doTest(inspections = listOf(AngularInaccessibleSymbolInspection::class.java),
           dependencies = listOf(ANGULAR_CORE_13_3_5),
           configurators = listOf(Angular2TsConfigFile(strict = false)),
           files = listOf("private-html.html", "private-html.ts"))
  }

  @Test
  fun testInaccessibleSymbolInlineAot() {
    doTest(inspections = listOf(AngularInaccessibleSymbolInspection::class.java),
           dependencies = listOf(ANGULAR_CORE_13_3_5, TS_LIB),
           configurators = listOf(Angular2TsConfigFile(strict = false)),
           files = listOf("private-inline.ts"))
  }

  @Test
  fun testInaccessibleSymbolStrict() {
    doTest(inspections = listOf(AngularInaccessibleSymbolInspection::class.java),
           dependencies = listOf(ANGULAR_CORE_17_3_0, TS_LIB),
           configurators = listOf(Angular2TsConfigFile()),
           files = listOf("inaccessibleSymbolStrict.ts"))
  }

  @Test
  fun testInaccessibleSymbolPrivateAllowed() {
    doTest(inspections = listOf(AngularInaccessibleSymbolInspection::class.java),
           dependencies = listOf(ANGULAR_CORE_22_2_2, TS_LIB),
           configurators = listOf(Angular2TsConfigFile()),
           files = listOf("inaccessibleSymbolPrivateAllowed.ts"))
  }

  @Test
  fun testUnknownBlock1() {
    doTest(1,
           "foo@b<caret>ar.com",
           "Escape '@' with '&#",
           inspections = listOf(AngularIncorrectBlockUsageInspection::class.java),
           dependencies = listOf(ANGULAR_CORE_17_3_0),
           files = listOf("unknownBlock.html"))
  }

  @Test
  fun testUnknownBlock2() {
    doTest(2,
           "something@f<caret>or.change.com",
           "Escape '@' with '&commat;'",
           inspections = listOf(AngularIncorrectBlockUsageInspection::class.java),
           dependencies = listOf(ANGULAR_CORE_17_3_0),
           files = listOf("unknownBlock.html"))
  }

  @Test
  fun testUnknownBlock3() {
    doTest(3,
           "to @foo o<caret>n",
           "Escape '@' with '&#",
           inspections = listOf(AngularIncorrectBlockUsageInspection::class.java),
           dependencies = listOf(ANGULAR_CORE_17_3_0),
           files = listOf("unknownBlock.html"))
  }

  @Test
  fun testUnknownBlock4() {
    doTest(4,
           "no @<caret> block name",
           "Escape '@' with '&#",
           inspections = listOf(AngularIncorrectBlockUsageInspection::class.java),
           dependencies = listOf(ANGULAR_CORE_17_3_0),
           files = listOf("unknownBlock.html"))
  }

  @Test
  fun testUnknownBlockInjected() {
    doTest(1,
           "the @<caret>unknown block",
           "Escape '@' with '&#",
           inspections = listOf(AngularIncorrectBlockUsageInspection::class.java),
           dependencies = listOf(ANGULAR_CORE_17_3_0),
           files = listOf("unknownBlockInjected.ts"))
  }

  @Test
  fun testBraceEscape() {
    doTest(1,
           "e {<caret> a",
           "Escape '{' with '&#123;'",
           inspections = listOf(AngularIncorrectBlockUsageInspection::class.java),
           dependencies = listOf(ANGULAR_CORE_16_2_8),
           files = listOf("braceEscape.html"))
  }

  @Test
  fun testBraceEscapeNg17_1() {
    doTest(1,
           "e {<caret> a",
           "Escape '{' with '&#123;'",
           inspections = listOf(AngularIncorrectBlockUsageInspection::class.java),
           dependencies = listOf(ANGULAR_CORE_17_3_0),
           files = listOf("braceEscapeNg17.html"))
  }

  @Test
  fun testBraceEscapeNg17_2() {
    doTest(2,
           "closing }<caret>",
           "Escape '",
           inspections = listOf(AngularIncorrectBlockUsageInspection::class.java),
           dependencies = listOf(ANGULAR_CORE_17_3_0),
           files = listOf("braceEscapeNg17.html"))
  }

  @Test
  fun testDeferBlockOnParameter() {
    doTest(inspections = listOf(AngularDeferBlockOnTriggerInspection::class.java),
           dependencies = listOf(ANGULAR_CORE_17_3_0),
           files = listOf("defer-block-on-trigger.html"))
  }

  @Test
  fun testCreateSignalInput() {
    doTest(
      location = "[te<caret>st]=\"test\"",
      quickFixName = Angular2Bundle.message("angular.quickfix.template.create-signal-input.name", "test"),
      inspections = listOf(AngularUndefinedBindingInspection::class.java),
      dependencies = listOf(ANGULAR_CORE_17_3_0),
      files = listOf("signal-input.ts")
    )
  }

  @Test
  fun testCreateRequiredSignalInput() {
    doTest(
      location = "[te<caret>st]=\"test\"",
      quickFixName = Angular2Bundle.message("angular.quickfix.template.create-required-input.name", "test"),
      inspections = listOf(AngularUndefinedBindingInspection::class.java),
      dependencies = listOf(ANGULAR_CORE_17_3_0),
      files = listOf("signal-input-required.ts")
    )
  }

  @Test
  fun testCreateModelInput() {
    doTest(
      location = "[te<caret>st]=\"test\"",
      quickFixName = Angular2Bundle.message("angular.quickfix.template.create-model.name", "test"),
      inspections = listOf(AngularUndefinedBindingInspection::class.java),
      dependencies = listOf(ANGULAR_CORE_17_3_0),
      files = listOf("model-input.ts")
    )
  }

  @Test
  fun testCreateRequiredModelInput() {
    doTest(
      location = "[te<caret>st]=\"test\"",
      quickFixName = Angular2Bundle.message("angular.quickfix.template.create-required-model.name", "test"),
      inspections = listOf(AngularUndefinedBindingInspection::class.java),
      dependencies = listOf(ANGULAR_CORE_17_3_0),
      files = listOf("model-input-required.ts")
    )
  }

  @Test
  fun testUncalledSignalLengthPropertyAccess1() =
    doTest(
      testNr = 1,
      location = "{{ this.test.le<caret>ngth }}",
      quickFixName = Angular2Bundle.message("angular.inspection.uncalled-signal-length-property-access.quick-fix.message"),
      inspections = listOf(AngularUncalledSignalLengthPropertyAccessInspection::class.java),
      dependencies = listOf(ANGULAR_CORE_20_1_4),
      files = listOf("uncalled-signal-length-property-access.html", "uncalled-signal-length-property-access.ts"),
      configurators = listOf(Angular2TsConfigFile(strictNullChecks = true)),
    )

  @Test
  fun testUncalledSignalLengthPropertyAccess2() =
    doTest(
      testNr = 2,
      location = "{{ this.bar().le<caret>ngth }}",
      quickFixName = Angular2Bundle.message("angular.inspection.uncalled-signal-length-property-access.quick-fix.message"),
      inspections = listOf(AngularUncalledSignalLengthPropertyAccessInspection::class.java),
      dependencies = listOf(ANGULAR_CORE_20_1_4),
      files = listOf("uncalled-signal-length-property-access.html", "uncalled-signal-length-property-access.ts"),
      configurators = listOf(Angular2TsConfigFile(strictNullChecks = true)),
    )

  @Test
  fun testArrowFunctionWithBlockBody1() =
    doTest(
      testNr = 1,
      location = "{{ () => {<caret>a: 12} }}",
      quickFixName = Angular2Bundle.message("angular.quickfix.wrap-with-parentheses.family"),
      inspections = listOf(AngularUnsupportedSyntaxInspection::class.java),
      dependencies = listOf(ANGULAR_CORE_21_2_0, TS_LIB),
      files = listOf("arrowFunctionWithBlockBody.ts"),
      configurators = listOf(Angular2TsConfigFile(strictNullChecks = true)),
    )

  @Test
  fun testArrowFunctionWithBlockBody2() =
    doTest(
      testNr = 2,
      location = "{{ () => {<caret>} }}",
      quickFixName = Angular2Bundle.message("angular.quickfix.wrap-with-parentheses.family"),
      inspections = listOf(AngularUnsupportedSyntaxInspection::class.java),
      dependencies = listOf(ANGULAR_CORE_21_2_0, TS_LIB),
      files = listOf("arrowFunctionWithBlockBody.ts"),
      configurators = listOf(Angular2TsConfigFile(strictNullChecks = true)),
    )

  @Test
  fun testArrowFunctionWithBlockBody3() =
    doTest(
      testNr = 3,
      location = "{{ () => {<caret>return 12} }}",
      quickFixName = Angular2Bundle.message("angular.quickfix.wrap-with-parentheses.family"),
      inspections = listOf(AngularUnsupportedSyntaxInspection::class.java),
      dependencies = listOf(ANGULAR_CORE_21_2_0, TS_LIB),
      files = listOf("arrowFunctionWithBlockBody.ts"),
      configurators = listOf(Angular2TsConfigFile(strictNullChecks = true)),
    )

  @Test
  fun testMisconfiguredDeferTriggers1() =
    doTest(
      testNr = 1,
      location = "on immediate; on ti<caret>mer(100ms) ; on viewport(ref)",
      quickFixName = Angular2Bundle.message("angular.inspection.defer-trigger-misconfiguration.remove-trigger.fix"),
      inspections = listOf(AngularMisconfiguredDeferTriggerInspection::class.java),
      dependencies = listOf(ANGULAR_CORE_21_2_0, TS_LIB),
      files = listOf("misconfiguredDeferTriggers.ts"),
      configurators = listOf(Angular2TsConfigFile(strictNullChecks = true)),
    )

  @Test
  fun testMisconfiguredDeferTriggers2() =
    doTest(
      testNr = 2,
      location = "on immediate; on timer(100ms) ; o<caret>n viewport(ref)",
      quickFixName = Angular2Bundle.message("angular.inspection.defer-trigger-misconfiguration.remove-trigger.fix"),
      inspections = listOf(AngularMisconfiguredDeferTriggerInspection::class.java),
      dependencies = listOf(ANGULAR_CORE_21_2_0, TS_LIB),
      files = listOf("misconfiguredDeferTriggers.ts"),
      configurators = listOf(Angular2TsConfigFile(strictNullChecks = true)),
    )

  @Test
  fun testMisconfiguredDeferTriggers3() =
    doTest(
      testNr = 3,
      location = "on immediate;  prefetch on<caret> viewport",
      quickFixName = Angular2Bundle.message("angular.inspection.defer-trigger-misconfiguration.remove-trigger.fix"),
      inspections = listOf(AngularMisconfiguredDeferTriggerInspection::class.java),
      dependencies = listOf(ANGULAR_CORE_21_2_0, TS_LIB),
      files = listOf("misconfiguredDeferTriggers.ts"),
      configurators = listOf(Angular2TsConfigFile(strictNullChecks = true)),
    )

  @Test
  fun testMisconfiguredDeferTriggers4() =
    doTest(
      testNr = 4,
      location = "on timer(1s); prefetch on<caret> timer(2000ms)",
      quickFixName = Angular2Bundle.message("angular.inspection.defer-trigger-misconfiguration.remove-trigger.fix"),
      inspections = listOf(AngularMisconfiguredDeferTriggerInspection::class.java),
      dependencies = listOf(ANGULAR_CORE_21_2_0, TS_LIB),
      files = listOf("misconfiguredDeferTriggers.ts"),
      configurators = listOf(Angular2TsConfigFile(strictNullChecks = true)),
    )

  @Test
  fun testMisconfiguredDeferTriggers5() =
    doTest(
      testNr = 5,
      location = "on viewport(ref); prefetch on view<caret>port(ref)",
      quickFixName = Angular2Bundle.message("angular.inspection.defer-trigger-misconfiguration.remove-trigger.fix"),
      inspections = listOf(AngularMisconfiguredDeferTriggerInspection::class.java),
      dependencies = listOf(ANGULAR_CORE_21_2_0, TS_LIB),
      files = listOf("misconfiguredDeferTriggers.ts"),
      configurators = listOf(Angular2TsConfigFile(strictNullChecks = true)),
    )

  private fun doTestNoFix(
    location: String,
    inspection: Class<out LocalInspectionTool?>?,
    quickFixName: String,
  ) {
    if (inspection != null) {
      angular.fixture.enableInspections(inspection)
    }
    angular.fixture.configureDependencies()
    angular.fixture.configureByFiles(location)
    angular.fixture.checkHighlighting()
    assertNull(angular.fixture.getAvailableIntention(quickFixName))
  }

  private fun doTest(
    inspection: Class<out LocalInspectionTool?>,
    vararg files: String,
  ) {
    doTest(1, null, null, inspection, *files)
  }

  private fun doTest(
    testNr: Int = 1,
    location: String? = null,
    quickFixName: String? = null,
    inspection: Class<out LocalInspectionTool?>,
    vararg files: String,
  ) {
    doTest(testNr, location, quickFixName, listOf(inspection), files = files.toList())
  }

  private fun doTest(
    testNr: Int = 1,
    location: String? = null,
    quickFixName: String? = null,
    inspections: List<Class<out LocalInspectionTool?>>,
    dependencies: List<Angular2TestModule> = listOf(ANGULAR_CORE_8_2_14),
    configurators: List<PolySymbolsTestConfigurator> = emptyList(),
    files: List<String>,
  ) {
    angular.fixture.enableInspections(inspections)
    angular.doConfiguredTest(
      *dependencies.toTypedArray(),
      additionalFiles = files.drop(1),
      configureFileName = files[0],
      configurators = configurators,
    ) {
      checkHighlighting()
      if (location == null || quickFixName == null) {
        return@doConfiguredTest
      }
      moveToOffsetBySignature(location)
      launchAction(findSingleIntention(quickFixName))
      val lastDot = files[0].lastIndexOf('.')
      checkResultByFile(files[0].substring(0, lastDot) + ".after" + testNr + files[0].substring(lastDot))
    }
  }
}
