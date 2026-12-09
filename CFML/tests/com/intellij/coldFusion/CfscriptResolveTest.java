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
package com.intellij.coldFusion;

import com.intellij.coldFusion.UI.config.CfmlMappingsConfig;
import com.intellij.coldFusion.UI.config.CfmlProjectConfiguration;
import com.intellij.coldFusion.model.CfmlUtil;
import com.intellij.coldFusion.model.parsers.CfmlElementTypes;
import com.intellij.coldFusion.model.psi.CfmlAssignmentExpression;
import com.intellij.coldFusion.model.psi.CfmlComponent;
import com.intellij.coldFusion.model.psi.CfmlFunction;
import com.intellij.coldFusion.model.psi.CfmlImplicitVariable;
import com.intellij.coldFusion.model.psi.CfmlParameter;
import com.intellij.coldFusion.model.psi.CfmlProperty;
import com.intellij.coldFusion.model.psi.CfmlReferenceExpression;
import com.intellij.coldFusion.model.psi.CfmlVariable;
import com.intellij.coldFusion.model.psi.impl.CfmlForImpl;
import com.intellij.coldFusion.model.psi.impl.CfmlFunctionImpl;
import com.intellij.coldFusion.model.psi.impl.CfmlFunctionParameterImpl;
import com.intellij.coldFusion.model.psi.impl.CfmlTagFunctionParameterImpl;
import com.intellij.coldFusion.model.psi.impl.CfmlTagLoopImpl;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.roots.ProjectRootManager;
import com.intellij.openapi.vfs.StandardFileSystems;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.pom.java.LanguageLevel;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiComment;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiMethod;
import com.intellij.psi.PsiNamedElement;
import com.intellij.psi.PsiReference;
import com.intellij.testFramework.IdeaTestUtil;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.JavaCodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import java.util.HashMap;
import java.util.Map;

import static com.intellij.testFramework.JavaCodeInsightFixtureKt.javaSharedModuleProjectFixture;
import static com.intellij.testFramework.JavaCodeInsightFixtureKt.javaSourceRootCodeInsightFixture;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Created by Lera Nikolaenko
 */
@TestApplication
public class CfscriptResolveTest {
  private static final TestFixture<Project> projectFixture =
    javaSharedModuleProjectFixture(LanguageLevel.JDK_1_7, module -> IdeaTestUtil.setModuleLanguageLevel(module, LanguageLevel.JDK_1_5));
  private final TestFixture<JavaCodeInsightTestFixture> codeInsightFixture =
    javaSourceRootCodeInsightFixture(projectFixture, CfmlTestUtil.BASE_TEST_DATA_PATH + "/resolve");
  private String myTestName;

  @BeforeEach
  void setUp(TestInfo testInfo) {
    myTestName = PlatformTestUtil.getTestName(testInfo.getTestMethod().orElseThrow().getName(), true);
  }

  static PsiClass addJavaClassTo(JavaCodeInsightTestFixture fixture) {
     return fixture.addClass("""
                               import java.util.Collection;
                               import java.util.Collections;
                               import java.util.LinkedList;

                               public class MyClass {
                                 private Collection<String> myCollection = new LinkedList<String>();
                                  \s
                                 public void add(String s) {
                                   myCollection.add(s);
                                 }
                                          \s
                                 public Collection<String> get() {
                                   return Collections.unmodifiableCollection(myCollection);
                                  \s
                                 }
                               }""");
  }

  static PsiFile addComponentsTo(JavaCodeInsightTestFixture fixture) {
    fixture.addFileToProject("ComponentWithConstructor.cfc",
                             """
                               <cfcomponent>
                               <cffunction name="init">
                                   <cfargument name="arg1">
                                   <cfargument name="arg2">
                               </cffunction></cfcomponent>""");
    fixture.addFileToProject("MyComponentName.cfc",
                             """
                               <cfcomponent>
                                   <cffunction name="func">
                                   </cffunction>
                               </cfcomponent>""");
    fixture.addFileToProject("MyInterfaceName.cfc",
                             """
                               <cfinterface>
                                   <cffunction name="func">
                                   </cffunction>
                               </cfinterface>""");
    fixture.addFileToProject("MyComponentToResolve.cfc", """
      <cfcomponent>
      <cffunction name="init">
          <cfreturn this>
      </cffunction>
          <cffunction name="foo">
      </cffunction>
      </cfcomponent>""");
    return fixture.addFileToProject("folder/subfolder/ComponentName.cfc",
                                    """
                                      <cfcomponent name = "ComponentName" extends="folder.subfolder.OtherComponentName">
                                          <cfproperty name="MyProperty" getter="true">
                                          <cffunction name="func1">
                                          </cffunction>

                                          <cffunction name="func2" returnType="MyComponentName">
                                          </cffunction>
                                      </cfcomponent>""");

  }

  static PsiFile addScriptComponentsTo(JavaCodeInsightTestFixture fixture) {
    return fixture.addFileToProject("folder/subfolder/ComponentName.cfc",
                                    """
                                      component {
                                          function func1(){}

                                          function func2() {}
                                      }""");

  }

  protected PsiElement resolveReferenceAtCaret() {
    PsiReference reference = codeInsightFixture.get().getReferenceAtCaretPositionWithAssertion(Util.getInputDataFileName(myTestName));
    return ReadAction.computeBlocking(() -> reference.resolve());
  }

  private void setDefaultState() {
    Project project = codeInsightFixture.get().getProject();
    Map<String, String> mappings = new HashMap<>();
    for (VirtualFile root : ProjectRootManager.getInstance(project).getContentRoots()) {
      String directoryName = root.getPresentableUrl() + "/folder/subfolder";
      VirtualFile fileByUrl = StandardFileSystems.local().findFileByPath(directoryName);
      if (fileByUrl != null) {
        mappings.put("myfolder/subfolder", directoryName);
      }
    }

    CfmlProjectConfiguration.getInstance(project).loadState(new CfmlProjectConfiguration.State(new CfmlMappingsConfig(mappings)));
  }

  private void restoreDefaultState() {
    CfmlProjectConfiguration.getInstance(codeInsightFixture.get().getProject()).loadState(new CfmlProjectConfiguration.State());
  }

  private static void assertAssignmentVariable(PsiElement element) {
    final PsiElement referenceExpression = element.getParent();
    assertInstanceOf(CfmlReferenceExpression.class, referenceExpression);
    final PsiElement assignmentExpression = referenceExpression.getParent();
    assertInstanceOf(CfmlAssignmentExpression.class, assignmentExpression);
  }

    @Test
    public void testInvokeResolveToTagFromTag() {
        doTest("fName");
    }

    @Test
    public void testInvokeResolveToScriptFromTag() {
        doTest("fName");
    }

    @Test
    public void testInvokeResolveToTagFromScript() {
        doTest("fName");
    }

    @Test
    public void testInvokeResolveToScriptFromScript() {
        doTest("fName");
    }

    @Test
    public void testResolveImplicitConstructor() {
        JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
        addJavaClassTo(myFixture);
        doTest("MyClass");
    }

    private PsiElement doTest(String resolveName) {
      PsiElement element = resolveReferenceAtCaret();
      ReadAction.runBlocking(() -> {
        PsiNamedElement var = assertInstanceOf(PsiNamedElement.class, element);

        final String name = var.getName();
        assertNotNull(name);
        assertEquals(resolveName.toLowerCase(), name.toLowerCase());
      });
      return element;
    }

  @Test
  public void testJavaClassInComments() {
      JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
      addJavaClassTo(myFixture);
      PsiElement resolved = resolveReferenceAtCaret();
      ReadAction.runBlocking(() -> assertEquals("MyClass", assertInstanceOf(PsiClass.class, resolved).getName()));
  }

  @Test
  public void testJavaClassInCreateObject() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addJavaClassTo(myFixture);
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals("MyClass", assertInstanceOf(PsiClass.class, resolved).getName()));
  }

  @Test
  public void testJavaMethodResolve() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addJavaClassTo(myFixture);
    final PsiElement element = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals("add", assertInstanceOf(PsiMethod.class, element).getName()));
  }

  @Test
  public void testJavaMethodResolveCreatedFromComments() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addJavaClassTo(myFixture);
    final PsiElement element = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals("add", assertInstanceOf(PsiMethod.class, element).getName()));
  }

  @Test
  public void testDeeperJavaMethodsCall() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addJavaClassTo(myFixture);
    final PsiElement element = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals("iterator", assertInstanceOf(PsiMethod.class, element).getName()));
  }

  @Test
  public void testEa39634() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addJavaClassTo(myFixture);
    assertNull(resolveReferenceAtCaret());
  }

  @Test
  public void testScriptFunctionParametersResolev() {
    final PsiElement element = doTest("parameter");
    assertInstanceOf(CfmlFunctionParameterImpl.class, element);
  }

  @Test
  public void testTagFunctionParametersResolev() {
    final PsiElement element = doTest("arg");
    assertInstanceOf(CfmlTagFunctionParameterImpl.class, element);
  }

  @Test
  public void testScopedParameterResolve() {
    final PsiElement element = doTest("arg");
    assertInstanceOf(CfmlTagFunctionParameterImpl.class, element);
  }

  @Test
  public void testScopedParameterResolve2() {
    final PsiElement element = doTest("arg");
    assertInstanceOf(CfmlTagFunctionParameterImpl.class, element);
  }

  @Test
  public void testScopedNamesDistinguishing() {
    final PsiElement element = doTest("name");
    ReadAction.runBlocking(() -> {
      assertAssignmentVariable(element);
      assertInstanceOf(CfmlVariable.class, element);
    });
  }

  @Test
  public void testResolveScopedVariablesInScript() {
    final PsiElement element = doTest("atest4");
    ReadAction.runBlocking(() -> {
      assertAssignmentVariable(element);
      assertInstanceOf(CfmlVariable.class, element);
      assertInstanceOf(CfmlReferenceExpression.class, element.getParent());
      assertTrue(CfmlUtil.isSearchedScope(((CfmlReferenceExpression)element.getParent()).getScope().getText()));
    });
  }

  @Test
  public void testResolveFromReturn() {
    final PsiElement element = doTest("param");
    assertInstanceOf(CfmlTagFunctionParameterImpl.class, element);
  }

  @Test
  public void testResolveToDefinitionWithVar() {
    final PsiElement element = doTest("variable");
    ReadAction.runBlocking(() -> {
      assertInstanceOf(CfmlVariable.class, element);
      assertAssignmentVariable(element);
      assertEquals(element.getParent().getParent().getText(),
                   "var variable = 10");
    });
  }

  @Test
  public void testResolveToFirstOccurence() {
    final PsiElement element = doTest("variable");
    ReadAction.runBlocking(() -> {
      assertInstanceOf(CfmlVariable.class, element);
      assertAssignmentVariable(element);
      assertEquals(element.getParent().getParent().getLastChild().getNode().getElementType(),
                   CfmlElementTypes.INTEGER_LITERAL);
    });
  }

  @Test
  public void testResolveToScriptFunctionParameter() {
    final PsiElement element = doTest("var2");
    assertInstanceOf(CfmlFunctionParameterImpl.class, element);
  }

  @Test
  public void testRecursiveScriptFunctionResolve() {
    final PsiElement element = doTest("myFunction");
    assertInstanceOf(CfmlFunctionImpl.class, element);
  }

  @Test
  public void testResolveJavaLoaderToComment() {
    final PsiElement element = doTest("myLoader");
    ReadAction.runBlocking(() -> {
      assertInstanceOf(CfmlImplicitVariable.class, element);
      assertInstanceOf(PsiComment.class, element.getParent());
    });
  }

  @Test
  public void testResolveClassFromJavaLoaderCreateMethod() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addJavaClassTo(myFixture);
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals("MyClass", assertInstanceOf(PsiClass.class, resolved).getName()));
  }

  @Test
  public void testResolveAssignment() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    // EA-36015
    addJavaClassTo(myFixture);
    assertNull(resolveReferenceAtCaret());
  }

  @Test
  public void testResolveToNewFunctionSyntax() {
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals("someFunction", assertInstanceOf(CfmlFunctionImpl.class, resolved).getName()));
  }

  @Test
  public void testResolveParameterToNewFunctionSyntax() {
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals("param", assertInstanceOf(CfmlFunctionParameterImpl.class, resolved).getName()));
  }

  @Test
  public void testResolveScopedVariableToComment() {
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertInstanceOf(PsiComment.class, assertInstanceOf(CfmlImplicitVariable.class, resolved).getParent()));
  }

  @Test
  public void testResolveToNearestAssignment() {
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> {
      PsiElement parent = assertInstanceOf(CfmlReferenceExpression.class, assertInstanceOf(CfmlVariable.class, resolved).getParent()).getParent();
      assertInstanceOf(CfmlAssignmentExpression.class, parent);
      assertEquals(parent.getText(), "obj = 1");
    });
  }

  @Test
  public void testResolveComponentByImportAndPrefix() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    myFixture.configureByFiles("mydir/MyComponentTest.cfc");
    addComponentsTo(myFixture);
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlComponent.class, resolved).getName(), "MyComponentTest"));
  }

  @Test
  public void testResolveComponentInCreateObject() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addComponentsTo(myFixture);
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlComponent.class, resolved).getName(), "ComponentName"));
  }

  @Test
  public void testResolveComponentInCreateObjectWithoutFirstParameter() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addComponentsTo(myFixture);
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlComponent.class, resolved).getName(), "ComponentName"));
  }

  @Test
  public void testResolveMultipleFunctionCall() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addComponentsTo(myFixture);
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlFunction.class, resolved).getName(), "foo"));
  }

  @Test
  public void testResolveFunctionCallAfterConstructorCall() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addComponentsTo(myFixture);
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlFunction.class, resolved).getName(), "foo"));
  }


  @Test
  public void testResolveScriptComponentInCreateObjectWithoutFirstParameter() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addScriptComponentsTo(myFixture);
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlComponent.class, resolved).getName(), "ComponentName"));
  }

  @Test
  public void testResolveFunctionDefinedLaterFromScript() {
    final PsiElement element = doTest("func2");
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlFunction.class, element).getName(), "func2"));
  }

  @Test
  public void testResolveFunctionDefinedLaterFromInvokeTag() {
    final PsiElement element = doTest("func2");
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlFunction.class, element).getName(), "func2"));
  }

  @Test
  public void testResolutionArgumentsNamesFromTag() {
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlParameter.class, resolved).getName(), "argument1"));
  }

  @Test
  public void testResolutionArgumentsNamesFromScriptFunction() {
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlParameter.class, resolved).getName(), "argument2"));
  }

  @Test
  public void testResolutionArgumentsNamesWithReferenceFromTag() {
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlParameter.class, resolved).getName(), "argument1"));
  }

  @Test
  public void testResolutionArgumentsNamesWithReferenceFromScriptFunction() {
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlParameter.class, resolved).getName(), "argument2"));
  }

  @Test
  public void testResolveArgumentFromScript() {
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlParameter.class, resolved).getName(), "arg"));
  }

  @Test
  public void testResolveToCfsilent() {
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlVariable.class, resolved).getName(), "variable"));
  }

  @Test
  public void testResolveSuperMethod() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addComponentsTo(myFixture);
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlFunction.class, resolved).getName(), "func1"));
  }

  @Test
  public void testThisToComponent() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addComponentsTo(myFixture);
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlFunctionImpl.class, resolved).getName(), "MyFunction"));
  }

  @Test
  public void testThisFunction() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addComponentsTo(myFixture);
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlFunction.class, resolved).getName(), "MyFunction"));
  }

  @Test
  public void testResolveToPropertyTag() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addComponentsTo(myFixture);
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlProperty.class, resolved).getName(), "MyProperty"));
  }

  @Test
  public void testResolveToPropertyFromScopedVariable() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addComponentsTo(myFixture);
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlProperty.class, resolved).getName(), "myProperty"));
  }

  @Test
  public void testResolveToProperty() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addComponentsTo(myFixture);
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlProperty.class, resolved).getName(), "myProperty"));
  }

  @Test
  public void testResolveImplicitlyDefinedSetter() {
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlProperty.class, resolved).getName(), "MyProperty"));
  }

  @Test
  public void testResolveImplicitlyDefinedGetter() {
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlProperty.class, resolved).getName(), "MyProperty"));
  }

  @Test
  public void testResolveImplicitGetterToSuper() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addComponentsTo(myFixture);
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlProperty.class, resolved).getName(), "MyProperty"));
  }

  @Test
  public void testResolveToForIn() {
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlForImpl.Variable.class, resolved).getName(), "item"));
  }

  @Test
  public void testResovlePropertyToNameAttribute() {
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlProperty.class, resolved).getName(), "prop"));
  }

  @Test
  public void testResolveSimpleNew() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addComponentsTo(myFixture);
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlComponent.class, resolved).getName(), "MyComponentName"));
  }

  @Test
  public void testResolveCompoundNew() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addComponentsTo(myFixture);
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlComponent.class, resolved).getName(), "ComponentName"));
  }

  @Test
  public void testResolveStringedNew() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addComponentsTo(myFixture);
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlComponent.class, resolved).getName(), "MyComponentName"));
  }

  @Test
  public void testResolveScriptImport() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addComponentsTo(myFixture);
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlComponent.class, resolved).getName(), "ComponentName"));
  }

  @Test
  public void testResolveTagImport() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addComponentsTo(myFixture);
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlComponent.class, resolved).getName(), "ComponentName"));
  }

  @Test
  public void testResolveNewWithImport() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addComponentsTo(myFixture);
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlComponent.class, resolved).getName(), "ComponentName"));
  }

  @Test
  public void testResolveNewWithMappings() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addComponentsTo(myFixture);
    setDefaultState();
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlComponent.class, resolved).getName(), "ComponentName"));
    restoreDefaultState();
  }

  @Test
  public void testResolveNewWithImportWithMappings() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addComponentsTo(myFixture);
    setDefaultState();
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlComponent.class, resolved).getName(), "ComponentName"));
    restoreDefaultState();
  }

  @Test
  public void testResolveNewArgumentToConstructorArgumentIfPresent() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addComponentsTo(myFixture);
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlParameter.class, resolved).getName(), "arg1"));
  }

  @Test
  public void testResolveStringedNewArgumentToConstructorArgumentIfPresent() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addComponentsTo(myFixture);
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlParameter.class, resolved).getName(), "arg1"));
  }

  @Test
  public void testResolveMethodAfterAssignmentWithNew() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addComponentsTo(myFixture);
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlFunction.class, resolved).getName(), "func"));
  }

  @Test
  public void testResolveToTrulyDefinitionRatherThanToAssignment() {
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlProperty.class, resolved).getName(), "var1"));
  }

  @Test
  public void testResolveToInterface() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addComponentsTo(myFixture);
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlComponent.class, resolved).getName(), "MyInterfaceName"));
  }

  @Test
  public void testResolveForVariable() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addComponentsTo(myFixture);
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlTagLoopImpl.Variable.class, resolved).getName(), "index1"));
  }

  @Test
  public void testResolveFunctionFromCreateObject() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addComponentsTo(myFixture);
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlFunction.class, resolved).getName(), "func2"));
  }

  @Test
  public void testResolveFunctionFromFunctionReturnType() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addComponentsTo(myFixture);
    PsiElement resolved = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> assertEquals(assertInstanceOf(CfmlFunction.class, resolved).getName(), "func"));
  }

  @Test
  public void testMethodResolveInComponentAfterSuper() {
    JavaCodeInsightTestFixture myFixture = codeInsightFixture.get();
    addComponentsTo(myFixture);
    PsiElement element = resolveReferenceAtCaret();
    ReadAction.runBlocking(() -> {
      assertInstanceOf(CfmlFunction.class, element);
      assertEquals("ComponentName", assertInstanceOf(CfmlComponent.class, element.getParent()).getName());
    });
  }


}
