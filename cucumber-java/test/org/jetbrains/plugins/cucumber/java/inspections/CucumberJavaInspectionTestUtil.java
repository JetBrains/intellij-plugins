// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.plugins.cucumber.java.inspections;

import com.intellij.codeInsight.intention.IntentionAction;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.testFramework.fixtures.JavaCodeInsightTestFixture;
import com.intellij.testFramework.fixtures.LightJavaCodeInsightTestFixture;
import com.intellij.util.containers.ContainerUtil;
import org.jetbrains.plugins.cucumber.inspections.CucumberStepInspection;
import org.jetbrains.plugins.cucumber.java.CucumberJavaTestUtil;

import static org.junit.jupiter.api.Assertions.fail;

final class CucumberJavaInspectionTestUtil {
  static final String BASE_PATH = CucumberJavaTestUtil.RELATED_TEST_DATA_PATH + "inspections";

  private CucumberJavaInspectionTestUtil() {
  }

  /// Runs the "Create step" or the "Create all" quick fix on the unresolved step of `createStep/<test name>/test.feature`,
  /// and compares `StepDefs.java` with `StepDefs_fixed.txt`.
  static void doCreateStepTest(LightJavaCodeInsightTestFixture myFixture, boolean createAll) {
    myFixture.enableInspections(new CucumberStepInspection());
    myFixture.copyDirectoryToProject("createStep/" + myFixture.getTestName(true), "");
    myFixture.configureByFile("createStep/" + myFixture.getTestName(true) + "/test.feature");

    myFixture.checkHighlighting(true, false, false);

    final String fixName = createAll ? "Create all" : "Create step";
    final IntentionAction quickFix = ContainerUtil.find(myFixture.getAvailableIntentions(),
                                                        intentionAction -> intentionAction.getText().contains(fixName));

    if (quickFix != null) {
      myFixture.launchAction(quickFix);
      VirtualFile expectedFile = myFixture.findFileInTempDir("StepDefs.java");
      myFixture.openFileInEditor(expectedFile);
      myFixture.checkResultByFile("createStep/" + myFixture.getTestName(true) + "/StepDefs_fixed.txt");
    }
    else {
      fail("Quick fix not found");
    }
  }

  /// Adds the Cucumber 1 annotations `Given`, `When`, `Then` and `Before` to the project.
  static void addCucumberAnnotations(JavaCodeInsightTestFixture myFixture) {
    myFixture.addClass("""
                         package cucumber.api.java.en;
                         
                         import java.lang.annotation.ElementType;
                         import java.lang.annotation.Retention;
                         import java.lang.annotation.RetentionPolicy;
                         import java.lang.annotation.Target;
                         
                         @Retention(RetentionPolicy.RUNTIME)
                         @Target(ElementType.METHOD)
                         public @interface Given {
                             String value();
                         
                             int timeout() default 0;
                         }
                         
                         """);

    myFixture.addClass("""
                         package cucumber.api.java.en;
                         
                         import java.lang.annotation.ElementType;
                         import java.lang.annotation.Retention;
                         import java.lang.annotation.RetentionPolicy;
                         import java.lang.annotation.Target;
                         
                         @Retention(RetentionPolicy.RUNTIME)
                         @Target(ElementType.METHOD)
                         public @interface When {
                             String value();
                         
                             int timeout() default 0;
                         }
                         
                         """);

    myFixture.addClass("""
                         package cucumber.api.java.en;
                         
                         import java.lang.annotation.ElementType;
                         import java.lang.annotation.Retention;
                         import java.lang.annotation.RetentionPolicy;
                         import java.lang.annotation.Target;
                         
                         @Retention(RetentionPolicy.RUNTIME)
                         @Target(ElementType.METHOD)
                         public @interface Then {
                             String value();
                         
                             int timeout() default 0;
                         }
                         
                         """);

    myFixture.addClass("""
                         package cucumber.annotation;
                         
                         import java.lang.annotation.ElementType;
                         import java.lang.annotation.Retention;
                         import java.lang.annotation.RetentionPolicy;
                         import java.lang.annotation.Target;
                         
                         @Retention(RetentionPolicy.RUNTIME)
                         @Target(ElementType.METHOD)
                         public @interface Before {
                             /**
                              * @return a tag expression
                              */
                             String[] value() default {};
                         
                             /**
                              * @return max amount of time this is allowed to run for. 0 (default) means no restriction.
                              */
                             int timeout() default 0;
                         }
                         """);
  }
}
