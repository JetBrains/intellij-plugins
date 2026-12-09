/*
 * Copyright 2000-2013 JetBrains s.r.o.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.intellij.coldFusion

import com.intellij.codeInsight.completion.impl.CamelHumpMatcher
import com.intellij.coldFusion.UI.config.CfmlMappingsConfig
import com.intellij.coldFusion.UI.config.CfmlProjectConfiguration
import com.intellij.coldFusion.model.CfmlLanguage
import com.intellij.javaee.ExternalResourceManagerEx
import com.intellij.openapi.application.readAction
import com.intellij.openapi.project.Project
import com.intellij.openapi.roots.ProjectRootManager
import com.intellij.openapi.vfs.StandardFileSystems
import com.intellij.psi.PsiClass
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.common.timeoutRunBlocking
import com.intellij.testFramework.fixtures.JavaCodeInsightTestFixture
import com.intellij.testFramework.javaSharedModuleProjectFixture
import com.intellij.testFramework.javaSourceRootCodeInsightFixture
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.xml.util.XmlUtil
import org.jetbrains.annotations.NonNls
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInfo
import java.util.Arrays

@TestApplication
class CfmlCompletionTest {
  private val myFixture by javaSourceRootCodeInsightFixture(projectFixture, CfmlTestUtil.BASE_TEST_DATA_PATH + "/completion")
  private val project: Project get() = myFixture.project
  private lateinit var testName: String

  @BeforeEach
  fun setUp(testInfo: TestInfo) {
    testName = PlatformTestUtil.getTestName(testInfo.testMethod.get().name, true)
    CamelHumpMatcher.forceStartMatching(myFixture.testRootDisposable)
  }

  @Test
  fun testAttributeCompletionAtFileEnd() {
    doTest()
  }

  @Test
  fun testAttributeCompletionAtFileMiddle() {
    doTest()
  }

  @Test
  fun testAttributeVariants() {
    doTestCompletionVariants("returntype", "returnformat", "roles")
  }

  @Test
  fun testAccessorsCompletion() {
    myFixture.addFileToProject("MyPropertyTagComponent.cfc", "<cfcomponent accessors=\"true\">\n" +
                                                             "\t<cfproperty name=\"Foo\" type=\"STRING\">\n" +
                                                             "</cfcomponent>")
    doTestCompletionVariants("getFoo()", "setFoo()", "Foo")
  }

  @Test
  fun testPropertyGetterCompletion() {
    myFixture.addFileToProject("MyPropertyTagComponent.cfc", "<cfcomponent>\n" +
                                                             "\t<cfproperty name=\"Foo\" getter=\"true\" type=\"STRING\">\n" +
                                                             "</cfcomponent>")
    doTestCompletionVariants("getFoo()", "Foo")
  }

  @Test
  fun testPropertySetterCompletion() {
    myFixture.addFileToProject("MyPropertyTagComponent.cfc", "<cfcomponent>\n" +
                                                             "\t<cfproperty name=\"Foo\" setter=\"true\" type=\"STRING\">\n" +
                                                             "</cfcomponent>")
    doTestCompletionVariants("setFoo()", "Foo")
  }

  @Test
  fun testPropertyAccessorCompletionForPersistentComponent() {
    myFixture.addFileToProject("MyPropertyTagComponent.cfc", "<cfcomponent persistent=\"true\">\n" +
                                                             "\t<cfproperty name=\"foo\" type=\"STRING\">\n" +
                                                             "</cfcomponent>")
    doTestCompletionVariants("setFoo()", "getFoo()", "foo")
  }


  @Test
  fun testMappedSuperClassCompletionInComponentTag() {
    doTest()
  }

  @Test
  fun testMappedSuperClassCompletionInScriptComponent() {
    doTest()
  }

  @Test
  fun testAttributeVariantsInPropertyTag() {
    doTest()
  }

  @Test
  fun testAttributeVariantsInStartProperty() {
    doTestCompletionContainsVariants("name", "notnull")
  }

  @Test
  fun testAttributeOrmTypeInProperty() {
    doTest()
  }

  @Test
  fun testReturnTypeCompletion() {
    addOneComponentTo(myFixture)
    doTestCompletionContainsVariants("func1", "func2")
  }

  @Test
  fun testReturnTypeCompletionInScriptFunctionDefinition() {
    doTestCompletionContainsVariants("String", "void", "Numeric")
  }

  @Test
  fun testTagCompletionAtFileEnd() {
    doTestCompletionVariants("cffunction", "cffeed", "cffileupload", "cffinally", "cffile", "cfflush", "cfform", "cfformgroup",
                             "cfformitem", "cfftp")
  }

  @Test
  fun testTagCompletionAfterAngleBracket() {
    val manager = ExternalResourceManagerEx.getInstanceEx()
    val doctype = manager.getDefaultHtmlDoctype(project)
    manager.setDefaultHtmlDoctype(XmlUtil.XHTML_URI, project)
    try {
      doTestCompletionContainsVariants("cffunction", "center", "cfset", "h1")
    }
    finally {
      manager.setDefaultHtmlDoctype(doctype, project)
    }
  }

  @Test
  fun testTagCompletionAfterC() {
    val manager = ExternalResourceManagerEx.getInstanceEx()
    val doctype = manager.getDefaultHtmlDoctype(project)
    manager.setDefaultHtmlDoctype(XmlUtil.XHTML_URI, project)
    try {
      doTestCompletionContainsVariants("cffunction", "center", "cfset")
    }
    finally {
      manager.setDefaultHtmlDoctype(doctype, project)
    }
  }

  @Test
  fun testTagCompletionAfterCf() {
    doTestCompletionContainsVariants("cffunction", "cfset")
  }

  @Test
  fun testPropertyWordCompletionInScriptComponent() {
    doTest()
  }

  @Test
  fun testSecondPropertyWordCompletionInScriptComponent() {
    doTestCompletionContainsVariants("property")
  }

  @Test
  fun testNoPropertyWordCompletionInScriptComponent() {
    doTest()
  }

  @Test
  fun testFunctionNamesCompletion() {
    doTestCompletionVariants("mid", "min", "mineFunc", "minute")
  }

  @Test
  fun testVariableNamesCompletion() {
    doTestCompletionVariants("mid", "min", "mineVariable", "minute")
  }

  @Test
  fun testVariableAndFunctionNamesCompletion() {
    doTestCompletionVariants("mineFunction", "mineVariable", "mid", "min", "minute")
  }

  @Test
  fun testFunctionNameWithBracketsCompletion() {
    doTest()
  }

  @Test
  fun testClassInstanceCompletion() {
    addJavaClassTo(myFixture)
    doTestCompletionVariants("VERSION", "init", "init")
  }

  @Test
  fun testClassInstanceCompletionFromCreator() {
    addJavaClassTo(myFixture)
    doTestCompletionVariants("VERSION", "init", "init")
  }

  @Test
  fun testClassInstanceCompletionAfterInit() {
    addJavaClassTo(myFixture)
    doTestCompletionVariants("VERSION", "add", "equals", "get", "getClass", "hashCode", "notify", "notifyAll", "toString", "wait", "wait",
                             "wait")
  }

  @Test
  fun testClassInstanceCompletionAfterInitFromCreator() {
    addJavaClassTo(myFixture)
    doTestCompletionVariants("VERSION", "add", "equals", "get", "getClass", "hashCode", "notify", "notifyAll", "toString", "wait", "wait",
                             "wait")
  }

  @Test
  fun testVariableFromCommentCompletion() {
    doTest()
    // doTestCompletionVariants("user");
  }

  @Test
  fun testVariableFromCommentWithScopeCompletion() {
    doTest()
  }

  @Test
  fun testScopedVariableCompletion() {
    doTestCompletionVariants("removeCachedQuery", "request.user", "request.some", "reque")
  }

  @Test
  fun testAttributeValuesCompletion() {
    doTestCompletionVariants("cf_sql_bigint", "cf_sql_bit", "cf_sql_char", "cf_sql_blob", "cf_sql_clob", "cf_sql_date", "cf_sql_decimal",
                             "cf_sql_double", "cf_sql_float", "cf_sql_idstamp", "cf_sql_integer", "cf_sql_longvarchar", "cf_sql_money",
                             "cf_sql_money4", "cf_sql_numeric", "cf_sql_real", "cf_sql_refcursor", "cf_sql_smallint", "cf_sql_time",
                             "cf_sql_timestamp", "cf_sql_tinyint", "cf_sql_varchar")
  }


  @Test
  fun testAttributeValuesForCustomTagCompletion() {
    doTest()
  }

  @Throws(Throwable::class)
  @Test
  fun testAttributeCfloopArrayCompletionInCf8() {
    Util.runTestWithLanguageLevel({
                                    doTest()
                                    null
                                  }, CfmlLanguage.CF8, project)
  }

  @Test
  fun testAttributeCompletionWhenTagUppercased() {
    doTest()
  }

  @Test
  fun testTagFunctionArgumentsCompletion() {
    doTestCompletionVariants("arguments.some1", "arguments.some2")
  }

  @Test
  fun testScriptComponentAttributesCompletion() {
    doTestCompletionVariants("extends", "embedded", "entityname")
  }

  @Test
  fun testAutocompletePathToExpandPath() {
    addTwoComponents(myFixture)
    doTestCompletionVariants("MyComponent2.cfc", "MyComponent1.cfc", "autocompletePathToExpandPath.test.cfml")
  }

  @Test
  fun testAutocompletePathToExpandPathInScript() {
    addTwoComponents(myFixture)
    doTestCompletionVariants("MyComponent2.cfc", "MyComponent1.cfc", "autocompletePathToExpandPathInScript.test.cfml")
  }

  @Test
  fun testAutocompletePathToComponent() {
    addOneComponentTo(myFixture)
    doTest()
  }

  @Test
  fun testAutocompletePathToComponentInPresentOfMapping() {
    addOneComponentTo(myFixture)

    val mappings = HashMap<String, String>()
    for (root in ProjectRootManager.getInstance(project).contentRoots) {
      val directoryName = root.presentableUrl + "/folder/subfolder"
      val fileByUrl = StandardFileSystems.local().findFileByPath(directoryName)
      if (fileByUrl != null) {
        mappings["/myfolder/subfolder"] = directoryName
      }
    }

    val defaultState = CfmlProjectConfiguration.getInstance(project).state
    val state = CfmlProjectConfiguration.State(CfmlMappingsConfig(mappings))
    try {
      CfmlProjectConfiguration.getInstance(project).loadState(state)
      doTest()
    }
    finally {
      CfmlProjectConfiguration.getInstance(project).loadState(defaultState!!)
    }
  }

  @Test
  fun testAutocompletePathToIncludeTagInPresentOfMapping() {
    addOneComponentTo(myFixture)

    val mappings = HashMap<String, String>()
    for (root in ProjectRootManager.getInstance(project).contentRoots) {
      val directoryName = root.presentableUrl + "/folder/subfolder"
      val fileByUrl = StandardFileSystems.local().findFileByPath(directoryName)
      if (fileByUrl != null) {
        mappings["/myfolder/subfolder"] = directoryName
      }
    }

    val defaultState = CfmlProjectConfiguration.getInstance(project).state
    val state = CfmlProjectConfiguration.State(CfmlMappingsConfig(mappings))
    try {
      CfmlProjectConfiguration.getInstance(project).loadState(state)
      doTest()
    }
    finally {
      CfmlProjectConfiguration.getInstance(project).loadState(defaultState!!)
    }
  }

  @Test
  fun testAutocompletePathToModuleTag() {
    addTwoComponents(myFixture)
    doTestCompletionContainsVariants("MyComponent1.cfc", "MyComponent2.cfc")
  }

  @Test
  fun testNoCompletionToIncludeTagInPresentOfMapping() {
    addOneComponentTo(myFixture)

    val mappings = HashMap<String, String>()
    for (root in ProjectRootManager.getInstance(project).contentRoots) {
      val directoryName = root.presentableUrl + "/folder"
      val fileByUrl = StandardFileSystems.local().findFileByPath(directoryName)
      if (fileByUrl != null) {
        mappings["myfolder"] = directoryName
      }
    }

    val defaultState = CfmlProjectConfiguration.getInstance(project).state
    val state = CfmlProjectConfiguration.State(CfmlMappingsConfig())
    state.mapps = CfmlMappingsConfig(mappings)
    try {
      CfmlProjectConfiguration.getInstance(project).loadState(state)
      doTest()
    }
    finally {
      CfmlProjectConfiguration.getInstance(project).loadState(defaultState!!)
    }
  }

  @Test
  fun testAutocompletePathToScriptIncludeInPresentOfMappingWithEnteredPath() {
    addOneComponentToDir(myFixture)

    val mappings = HashMap<String, String>()
    for (root in ProjectRootManager.getInstance(project).contentRoots) {
      val directoryName = root.presentableUrl + "/subfolder"
      val fileByUrl = StandardFileSystems.local().findFileByPath(directoryName)
      if (fileByUrl != null) {
        mappings["/lot"] = directoryName
        mappings["/fot"] = directoryName
      }
    }

    val defaultState = CfmlProjectConfiguration.getInstance(project).state
    val state = CfmlProjectConfiguration.State(CfmlMappingsConfig())
    state.mapps = CfmlMappingsConfig(mappings)
    try {
      CfmlProjectConfiguration.getInstance(project).loadState(state)
      doTestCompletionContainsVariants("lot", "fot")
    }
    finally {
      CfmlProjectConfiguration.getInstance(project).loadState(defaultState!!)
    }
  }

  @Test
  fun testAutocompletePathToIncludeTagInPresentOfMappingWithFile() {
    addOneComponentToDir(myFixture)

    val mappings = HashMap<String, String>()
    for (root in ProjectRootManager.getInstance(project).contentRoots) {
      val directoryName = root.presentableUrl + "/subfolder"
      val fileByUrl = StandardFileSystems.local().findFileByPath(directoryName)
      if (fileByUrl != null) {
        mappings["/abc"] = directoryName
      }
    }

    val defaultState = CfmlProjectConfiguration.getInstance(project).state
    val state = CfmlProjectConfiguration.State(CfmlMappingsConfig(mappings))
    try {
      CfmlProjectConfiguration.getInstance(project).loadState(state)
      doTestCompletionContainsVariants("ComponentName.cfc")
    }
    finally {
      CfmlProjectConfiguration.getInstance(project).loadState(defaultState!!)
    }
  }


  @Test
  fun testAutocompletePathToScriptIncludeInPresentOfMapping() {
    addOneComponentTo(myFixture)

    val mappings = HashMap<String, String>()
    for (root in ProjectRootManager.getInstance(project).contentRoots) {
      val directoryName = root.presentableUrl + "/folder/subfolder"
      val fileByUrl = StandardFileSystems.local().findFileByPath(directoryName)
      if (fileByUrl != null) {
        mappings["/myfolder/subfolder"] = directoryName
      }
    }

    val defaultState = CfmlProjectConfiguration.getInstance(project).state
    val state = CfmlProjectConfiguration.State(CfmlMappingsConfig(mappings))
    try {
      CfmlProjectConfiguration.getInstance(project).loadState(state)
      doTest()
    }
    finally {
      CfmlProjectConfiguration.getInstance(project).loadState(defaultState!!)
    }
  }

  @Test
  fun testAutocompletePathToScriptIncludeInPresentOfMappingWithFile() {
    addOneComponentToDir(myFixture)

    val mappings = HashMap<String, String>()
    for (root in ProjectRootManager.getInstance(project).contentRoots) {
      val directoryName = root.presentableUrl + "/subfolder"
      val fileByUrl = StandardFileSystems.local().findFileByPath(directoryName)
      if (fileByUrl != null) {
        mappings["/subfolder"] = directoryName
      }
    }

    val defaultState = CfmlProjectConfiguration.getInstance(project).state
    val state = CfmlProjectConfiguration.State(CfmlMappingsConfig(mappings))
    try {
      CfmlProjectConfiguration.getInstance(project).loadState(state)
      doTestCompletionVariants("ComponentName.cfc")
    }
    finally {
      CfmlProjectConfiguration.getInstance(project).loadState(defaultState!!)
    }
  }

  @Test
  fun testCompleteChainFunctionsCall() {
    addOneComponentToResolve(myFixture)
    doTestCompletionVariants("init", "foo")
  }

  @Test
  fun testCompleteChainFunctionsCallAfterConstructorCall() {
    addOneComponentToResolve(myFixture)
    doTestCompletionVariants("init", "foo")
  }

  @Test
  fun testCompleteSuperFunctionsInTagDefinedComponent() {
    addOneComponentTo(myFixture)
    doTestCompletionVariants("func1", "func2")
  }

  @Test
  fun testCompleteSuperFunctionsInScriptDefinedComponent() {
    addOneComponentTo(myFixture)
    doTestCompletionVariants("this.func1", "this.func2")
  }

  @Test
  fun testFunctionsNamesCompletionFromFollowingDeclarations() {
    doTestCompletionVariants("func1", "func2", "func3", "func4", "func5")
  }

  @Test
  fun testCompletionArgumentsNames() {
    doTestCompletionVariants("argument1", "argument2", "argumentCollection")
  }

  @Test
  fun testCompletionArgumentsNamesFromScriptFunction() {
    doTestCompletionVariants("argument1", "argument2", "argumentCollection")
  }

  @Test
  fun testDoNotOfferDeclaredAttributes() {
    doTestCompletionVariants("hint", "default", "required", "type")
  }

  @Test
  fun testCompleteAfterElvis() {
    doTest()
  }

  @Test
  fun testArgumentCompletionAtCreateObject() {
    doTestCompletionContainsVariants("com", "component", "java", "corba", "webservice")
  }

  @Test
  fun testArgumentCompletionAtCompleteCreateObject() {
    doTestCompletionContainsVariants("com", "component", "java", "corba", "webservice")
  }

  @Test
  fun testTagArgumentCompletionAtCreateObject() {
    doTestCompletionContainsVariants("com", "component", "java", "corba", "webservice")
  }

  @Test
  fun testComponentArgumentCompletionAtCreateObject() {
    addOneComponentTo(myFixture)
    doTest()
  }

  @Test
  fun testComponentArgumentCompletionAtArgument() {
    addOneComponentTo(myFixture)
    doTest()
  }

  @Test
  fun testComponentArgumentCompletionAtReturnType() {
    addOneComponentTo(myFixture)
    doTest()
  }

  @Test
  fun testNoFunctionCompletionAtReturnType() {
    doTest()
  }

  @Test
  fun testComponentArgumentCompletionAtReturnTypeInScript() {
    addOneComponentTo(myFixture)
    doTest()
  }

  @Test
  fun testComponentArgumentCompletionAtArgumentInScript() {
    addOneComponentTo(myFixture)
    doTest()
  }

  @Test
  fun testPredefinedVariablesForTagCompletion() {
    doTestCompletionContainsVariants("recordcount", "columnlist", "currentrow")
  }

  @Test
  fun testPredefinedVariablesCompletion() {
    doTestCompletionContainsVariants("server.coldfusion.productversion", "server.coldfusion.rootdir")
  }

  @Test
  fun testInsertPackageName() {
    addJavaClassToSubPackage(myFixture)
    doTest()
  }

  @Test
  fun testVariableFromLocalScope() {
    doTest()
  }

  @Test
  fun testArgumentCollection() {
    doTest()
  }

  @Test
  fun testArgumentCollection2() {
    doTestCompletionVariants("argumentCollection", "argumentCollectionFoo")
  }

  @Test
  fun testTagPropertyCompletion() {
    doTestCompletionVariants("prop1", "prop2")
  }

  @Test
  fun testScopedPropertyCompletion() {
    doTestCompletionVariants("variables.prop1", "variables.prop2")
  }


  @Test
  fun testThisScopedVariableCompletion() {
    doTest()
  }


  @Test
  fun testPropertyCompletion() {
    doTestCompletionVariants("prop1", "prop2")
  }

  @Test
  fun testStandardFunctionArgumentName() {
    doTestCompletionVariants("number1", "number2", "numberFormat")
  }

  @Test
  fun testStandardFunctionArgumentName2() {
    doTest()
  }

  @Test
  fun testCfml183() {
    doTest()
  }

  @Test
  fun testCompleteNewArguments() {
    addOneComponentWithConstructorTo(myFixture)
    doTestCompletionVariants("arg1", "arg2", "argumentCollection")
  }

  @Test
  fun testCompleteNew() {
    addTwoComponents(myFixture)
    doTestCompletionVariants("MyComponent1", "MyComponent2")
  }

  @Test
  fun testCompleteStringedNew() {
    addTwoComponents(myFixture)
    doTestCompletionVariants("MyComponent1", "MyComponent2")
  }

  @Test
  fun testOneVariantForVariables() {
    doTestCompletionVariants("variables.var1", "variables.var2")
  }

  @Test
  fun testNoIntelliJIdeaRulezzSuggestion() {
    doTestCompletionVariants("fu1", "fu2")
  }

  @Test
  fun testCompleteCfloopIndices() {
    doTestCompletionVariants("index1", "index2")
  }

  @Test
  fun testGlobalVariablesCompletionInCfmlTagComponent() {
    doTest()
  }

  @Test
  fun testGlobalVariablesCompletionInScriptComponent() {
    doTest("\n")
  }

  @Test
  fun testScopedGlobalVariablesCompletionInCfmlTagComponent() {
    doTestCompletionContainsVariants("variables.injector")
  }

  private fun doTestCompletionContainsVariants(vararg items: String) {
    val inputDataFileName = Util.getInputDataFileName(testName)
    val variants = myFixture.getCompletionVariants(inputDataFileName)
    assertTrue(variants!!.containsAll(Arrays.asList(*items)))
  }

  private fun doTestCompletionVariants(@NonNls vararg items: String) {
    val inputDataFileName = Util.getInputDataFileName(testName)
    myFixture.testCompletionVariants(inputDataFileName, *items)
  }

  private fun doTest(type: String = "") {
    val inputDataFileName = Util.getInputDataFileName(testName)
    val expectedResultFileName = Util.getExpectedDataFileName(testName)
    val input = arrayOf(inputDataFileName)
    myFixture.testCompletionTyping(input, type, expectedResultFileName)
  }

  protected fun resolveReferenceAtCaret(): PsiElement? {
    val reference = myFixture.getReferenceAtCaretPositionWithAssertion(Util.getInputDataFileName(testName))
    return timeoutRunBlocking { readAction { reference.resolve() } }
  }

  companion object {
    private val projectFixture = javaSharedModuleProjectFixture()


    internal fun addJavaClassToSubPackage(fixture: JavaCodeInsightTestFixture) {
      fixture.addFileToProject("subPackage/MyClass.java", "package subPackage;\n" +
                                                          "\n" +
                                                          "public class MyClass {\n" +
                                                          "}")
    }

    internal fun addJavaClassTo(fixture: JavaCodeInsightTestFixture): PsiClass {
      return fixture.addClass("""import java.util.Collection;
import java.util.Collections;
import java.util.LinkedList;

public class MyClass {
  private Collection<String> myCollection = new LinkedList<String>();
  public static final int VERSION = 1;
  public MyClass() {}
  public void add(String s) {
    myCollection.add(s);
  }
  public Collection<String> get() {
    return Collections.unmodifiableCollection(myCollection);
                                }
  public static foo() {}
}""")
    }

    internal fun addOneComponentWithConstructorTo(fixture: JavaCodeInsightTestFixture): PsiFile {
      return fixture.addFileToProject("ComponentWithConstructor.cfc",
                                      "<cfcomponent>\n" +
                                      "<cffunction name=\"init\">\n" +
                                      "    <cfargument name=\"arg1\">\n" +
                                      "    <cfargument name=\"arg2\">\n" +
                                      "</cffunction>" +
                                      "</cfcomponent>")
    }

    internal fun addOneComponentToResolve(fixture: JavaCodeInsightTestFixture): PsiFile {
      return fixture.addFileToProject("MyComponentToResolve.cfc", "<cfcomponent>\n" +
                                                                  "<cffunction name=\"init\">\n" +
                                                                  "    <cfreturn this>\n" +
                                                                  "</cffunction>\n" +
                                                                  "    <cffunction name=\"foo\">\n" +
                                                                  "</cffunction>\n" +
                                                                  "</cfcomponent>")
    }

    internal fun addTwoComponents(fixture: JavaCodeInsightTestFixture): PsiFile {
      fixture.addFileToProject("MyComponent2.cfc",
                               "<cfcomponent>\n" + "</cfcomponent>")

      return fixture.addFileToProject("MyComponent1.cfc",
                                      "<cfcomponent>\n" + "</cfcomponent>")
    }

    internal fun addOneComponentTo(fixture: JavaCodeInsightTestFixture): PsiFile {
      return fixture.addFileToProject("folder/subfolder/ComponentName.cfc",
                                      "<cfcomponent>\n" +
                                      "    <cffunction name=\"func1\">\n" +
                                      "    </cffunction>\n" +
                                      "\n" +
                                      "    <cffunction name=\"func2\">\n" +
                                      "    </cffunction>\n" +
                                      "</cfcomponent>")

    }

    internal fun addOneComponentToDir(fixture: JavaCodeInsightTestFixture): PsiFile {
      return fixture.addFileToProject("subfolder/ComponentName.cfc",
                                      "<cfcomponent>\n" +
                                      "    <cffunction name=\"func1\">\n" +
                                      "    </cffunction>\n" +
                                      "\n" +
                                      "    <cffunction name=\"func2\">\n" +
                                      "    </cffunction>\n" +
                                      "</cfcomponent>")
    }
  }
}
