package com.intellij.aws.cloudformation.tests

import com.intellij.aws.cloudformation.references.CloudFormationMappingSecondLevelKeyReference
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.projectFixture
import org.junit.jupiter.api.Test

@TestApplication
class MappingSecondLevelKeyReferenceResolveTests {
  companion object {
    private val projectFixture = projectFixture(openAfterCreation = true)
  }

  private val myFixture by resolveTestFixture(projectFixture, CloudFormationMappingSecondLevelKeyReference::class.java, TestUtil.getTestDataFile("secondLevelKeyResolve"))

  @Test
  fun testFindInMapRefToSecondLevelKey() {
    myFixture.assertEntityResolve("findInMapRefToSecondLevelKey.template", "Arch")
  }
}
