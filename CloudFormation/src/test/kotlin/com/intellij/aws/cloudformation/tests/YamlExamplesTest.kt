package com.intellij.aws.cloudformation.tests

import com.intellij.aws.cloudformation.CloudFormationInspections
import com.intellij.aws.cloudformation.CloudFormationParser
import com.intellij.aws.cloudformation.CloudFormationProblem
import com.intellij.aws.cloudformation.inspections.YamlUnresolvedReferencesInspection
import com.intellij.codeInspection.InspectionManager
import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.File

@TestApplication
class YamlExamplesTest {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)

  @BeforeEach
  fun setUp() {
    myFixture.testDataPath = TestUtil.getTestDataPath("examples/yaml")
  }

  @Test
  fun test01() = runTest("cf-static-website-template.yaml")
  @Test
  fun test02() = runTest("demo-2013-07-02.yaml")
  @Test
  fun test03() = runTest("lab8-cfn-init-sample-solution.yaml")
  @Test
  fun test04() = runTest("NetworkStack.yaml")
  @Test
  fun test05() = runTest("nginx.yaml")
  @Test
  fun test06() = runTest("Provision.yaml")
  @Test
  fun test07() = runTest("RDS_MySQL_With_Read_Replica.yaml")
  @Test
  fun test08() = runTest("RDSStack.yaml")
  @Test
  fun test09() = runTest("samTemplate.yaml")
  @Test
  fun test10() = runTest("stemflow-apigateway.yml")
  @Test
  fun test11() = runTest("stemflow-vpc.yml")
  @Test
  fun test12() = runTest("WordPress_Single_Instance.yaml")
  @Test
  fun test13() = runTest("getatt-nested-stack.yaml")
  @Test
  fun test14() = runTest("select.yaml")
  @Test
  fun test15() = runTest("nested-sub-function.yaml")
  @Test
  fun test16() = runTest("serverless-swagger-cors.yaml")
  @Test
  fun test17() = runTest("serverless-kinesis-stream.yaml")
  @Test
  fun test18() = runTest("serverless-iot-backend.yaml")
  @Test
  fun test19() = runTest("serverless-multiple-transforms.yaml")
  @Test
  fun test20() = runTest("issue-121-no-errors.yaml")
  @Test
  fun test21() = runTest("globals1.yaml")
  @Test
  fun test22() = runTest("globals2.yaml")
  @Test
  fun test23() = runTest("serverless-function-version.yaml")
  @Test
  fun test24() = runTest("globals_http_api.yaml")
  @Test
  fun test25() = runTest("serverless_new_resource_types.yaml")

  @Test
  fun testParameters1() = runTest("parameters1.yaml")
  @Test
  fun testParameters2() = runTest("parameters2.yaml")
  @Test
  fun testParameters3() = runTest("parameters3.yaml")
  @Test
  fun testParameters4() = runTest("parameters4.yaml")
  @Test
  fun testParameters5() = runTest("parameters5.yaml")
  @Test
  fun testParameters6() = runTest("parameters6.yaml")
  @Test
  fun testParameters7() = runTest("parameters7.yaml")
  @Test
  fun testParametersSsmTypes() = runTest("parameters-ssm-types.yaml")

  @Test
  fun testFindInMapBroken() = runTest("findinmap_broken.yaml")
  @Test
  fun testFnSplit() = runTest("fn-split.yaml")
  @Test
  fun testFnCidr() = runTest("fn-cidr.yaml")
  @Test
  fun testFnJoinCommaDelimitedList() = runTest("fn-join-commadelimitedlist.yaml")
  @Test
  fun testRefSingleQuotes() = runTest("ref_single_quotes.yaml")

  fun runTest(fileName: String) {
    println("Working on $fileName")

    val file = myFixture.configureByFile(fileName)

    val actual = runReadActionBlocking {
      val parsed = CloudFormationParser.parse(file)
      val inspected = CloudFormationInspections.inspectFile(parsed)

      val unresolvedReferenceProblems = YamlUnresolvedReferencesInspection()
          .checkFile(file, InspectionManager.getInstance(file.project), true)!!
          .sortedBy { it.psiElement.textOffset }
          .map { CloudFormationProblem(it.psiElement, it.descriptionTemplate) }

      TestUtil.renderProblems(file, parsed.problems + inspected.problems + unresolvedReferenceProblems)
    }

    TestUtil.checkContent(
        File(myFixture.testDataPath, "$fileName.expected"),
        actual
    )
  }
}
