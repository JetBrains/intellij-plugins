package com.intellij.aws.cloudformation.tests

import com.intellij.aws.cloudformation.references.CloudFormationMappingFirstLevelKeyReference
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.projectFixture
import org.junit.jupiter.api.Test

@TestApplication
class MappingTopLevelKeyReferenceResolveTests {
  companion object {
    private val projectFixture = projectFixture(openAfterCreation = true)
  }

  private val myFixture by resolveTestFixture(projectFixture, CloudFormationMappingFirstLevelKeyReference::class.java, TestUtil.getTestDataFile("topLevelKeyResolve"))

  @Test
  fun testFindInMapRefToTopLevelKey() {
    myFixture.assertEntityResolve("findInMapRefToTopLevelKey.template", "m2.xlarge")
  }
}
