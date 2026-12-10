// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
@file:JvmName("CucumberJavaFixtures")

package org.jetbrains.plugins.cucumber.java

import com.intellij.openapi.application.PathManager
import com.intellij.testFramework.LightProjectDescriptor
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.fixtures.LightJavaCodeInsightTestFixture
import com.intellij.testFramework.fixtures.LightJavaProject
import com.intellij.testFramework.fixtures.lightJavaCodeInsightFixture
import com.intellij.testFramework.fixtures.lightJavaProjectFixture
import com.intellij.testFramework.junit5.fixture.TestFixture
import com.intellij.testFramework.junit5.fixture.testFixture
import java.util.function.Function

/**
 * Creates a [LightJavaCodeInsightTestFixture] in the module of [projectFixture], with the test data in [relatedTestDataPath].
 * Declare it as an instance field, and [projectFixture] as a static field with
 * [com.intellij.testFramework.fixtures.lightJavaProjectFixture] and the Cucumber descriptor of the class.
 *
 * [relatedTestDataPath] is the directory of the test data, relative to the home path.
 */
fun cucumberJavaCodeInsightFixture(
  projectFixture: TestFixture<LightJavaProject>,
  relatedTestDataPath: String,
): TestFixture<LightJavaCodeInsightTestFixture> {
  val codeInsightFixture = lightJavaCodeInsightFixture(projectFixture)
  return testFixture("cucumberJavaCodeInsightFixture") {
    val fixture = codeInsightFixture.init()
    fixture.testDataPath = PathManager.getHomePath() + relatedTestDataPath
    initialized(fixture) {}
  }
}

/**
 * Creates a [LightJavaProject] of the descriptor that [descriptor] gives for the test name, for one test.
 * Declare it as an instance field. Use it when the descriptors of a class add project libraries with equal names:
 * the module of [lightJavaCodeInsightFixture] changes for each descriptor, but the project libraries stay.
 *
 * [descriptor] gets the name of the test method without the `test` prefix, as `getTestName(false)` of JUnit 3 returns it.
 */
fun lightJavaProjectOfTestFixture(descriptor: Function<String, LightProjectDescriptor>): TestFixture<LightJavaProject> =
  testFixture("lightJavaProjectOfTestFixture") { context ->
    val testName = PlatformTestUtil.getTestName(context.extensionContext.requiredTestMethod.name, false)
    initialized(lightJavaProjectFixture(descriptor.apply(testName)).init()) {}
  }
