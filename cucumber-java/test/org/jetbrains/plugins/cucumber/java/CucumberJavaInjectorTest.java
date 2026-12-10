package org.jetbrains.plugins.cucumber.java;

import com.intellij.ide.highlighter.JavaFileType;
import com.intellij.openapi.project.Project;
import com.intellij.testFramework.fixtures.CodeInsightTestFixture;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.junit.jupiter.api.Test;

import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightFixture;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static org.junit.jupiter.api.Assertions.assertEquals;

@TestApplication
public class CucumberJavaInjectorTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();
  private final TestFixture<CodeInsightTestFixture> codeInsight = sharedCodeInsightFixture(projectFixture);

  @Test
  public void testRegexIntoHookAndStepAnnotation() {
    CodeInsightTestFixture myFixture = codeInsight.get();
    myFixture.configureByText(JavaFileType.INSTANCE,
                              """
                                package test;
                                
                                import cucumber.api.java.en.Given;
                                
                                public class MyStepdefs {
                                    @cucumber.api.java.en.Given("^te<caret>st step$")
                                    public void test_step() throws Throwable {
                                        // Express the Regexp above with the code you wish you had
                                
                                    }}"""
    );

    assertEquals(CucumberJavaInjector.regexpLanguage, myFixture.getFile().getLanguage());
  }
}
