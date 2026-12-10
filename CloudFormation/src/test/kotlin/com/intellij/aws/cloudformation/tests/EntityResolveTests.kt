package com.intellij.aws.cloudformation.tests

import com.intellij.aws.cloudformation.references.CloudFormationEntityReference
import com.intellij.aws.cloudformation.tests.ResolveTestFixture.Companion.NotResolved
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.projectFixture
import org.junit.jupiter.api.Test

@TestApplication
class EntityResolveTests {
  companion object {
    private val projectFixture = projectFixture(openAfterCreation = true)
  }

  private val myFixture by resolveTestFixture(projectFixture, CloudFormationEntityReference::class.java, TestUtil.getTestDataFile("resolve"))

  @Test
  fun testDependsOnSingle() {
    myFixture.assertEntityResolve("dependsOnSingle.template", "WebServerUser")
  }

  @Test
  fun testDependsOnMulti() {
    myFixture.assertEntityResolve("dependsOnMulti.template", "WebServerUser1", "WebServerUser2")
  }

  @Test
  fun testFindInMapRefToResource() {
    myFixture.assertEntityResolve("findInMapRefToResource.template", NotResolved)
  }

  @Test
  fun testFindInMapRefToMapping() {
    myFixture.assertEntityResolve("findInMapRefToMapping.template", "AWSInstanceType2Arch")
  }

  @Test
  fun testGetAttrParameterRef() {
    myFixture.assertEntityResolve("getAttrParameterRef.template", NotResolved)
  }

  @Test
  fun testGetAttrResourceRef() {
    myFixture.assertEntityResolve("getAttrResourceRef.template", "WebServerUser")
  }

  @Test
  fun testRefToResource() {
    myFixture.assertEntityResolve("refToResource.template", "WebServerUser")
  }

  @Test
  fun testRefToParameter() {
    myFixture.assertEntityResolve("refToParameter.template", "WebServerInstanceType")
  }

  @Test
  fun testRefToParameterInCloudFormationInterfaceParameterLabels() {
    myFixture.assertEntityResolve("refToParameterInCloudFormationInterfaceParameterLabels.template", "WebServer12InstanceType1", "WebServer12InstanceType2", NotResolved)
  }

  @Test
  fun testRefToParameterInCloudFormationInterfaceParameterGroups() {
    myFixture.assertEntityResolve("refToParameterInCloudFormationInterfaceParameterGroups.template", NotResolved, "WebServerInstanceType1", "WebServerInstanceType2")
  }

  @Test
  fun testRefToMapping() {
    myFixture.assertEntityResolve("refToMapping.template", NotResolved)
  }

  @Test
  fun testRefToOutput() {
    myFixture.assertEntityResolve("refToOutput.template", NotResolved, NotResolved)
  }

  @Test
  fun testConditionOnResource() = myFixture.assertEntityResolve("conditionOnResource.template", "CreateProdResources")

  @Test
  fun testShortRef() = myFixture.assertEntityResolve("shortRef.yaml", "WebServer")

  @Test
  fun testCondition() {
    myFixture.assertEntityResolve("condition.template", "CreateProdResources")
  }

  @Test
  fun testConditionInIf() {
    myFixture.assertEntityResolve("conditionInIf.template", "CreateProdResources")
  }
}
