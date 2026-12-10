package com.intellij.aws.cloudformation.tests

import com.intellij.aws.cloudformation.CloudFormationConstants
import com.intellij.aws.cloudformation.CloudFormationMetadataProvider
import com.intellij.codeInsight.completion.CompletionType
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@TestApplication
class YamlCompletionTest {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)
  private val predefinedAndECSCluster = (CloudFormationMetadataProvider.METADATA.predefinedParameters + "ECSCluster").toTypedArray()
  private fun Array<String>.withQuotes(quote: String): Array<String> = this.map { "$quote$it$quote" }.toTypedArray()

  @Test
  fun testRefNoQuotes() = checkBasicCompletion("ref_no_quotes.yaml", *predefinedAndECSCluster)
  @Test
  fun testRefSingleQuotes() = checkBasicCompletion("ref_single_quotes.yaml", *predefinedAndECSCluster)
  @Test
  fun testRefSingleQuotes2() = checkBasicCompletion("ref_single_quotes_2.yaml", *predefinedAndECSCluster)
  @Test
  fun testRefSingleQuotes3() = checkBasicCompletion("ref_single_quotes_3.yaml", *predefinedAndECSCluster.withQuotes("'"))
  @Test
  fun testRefDoubleQuotes() = checkBasicCompletion("ref_double_quotes.yaml", *predefinedAndECSCluster.withQuotes("\""))
  @Test
  fun testRefDoubleQuotes2() = checkBasicCompletion("ref_double_quotes_2.yaml", *predefinedAndECSCluster)
  @Test
  fun testRefDoubleQuotes3() = checkBasicCompletion("ref_double_quotes_3.yaml", *predefinedAndECSCluster.withQuotes("\""))

  @Test
  fun testResourceProperty1() = checkBasicCompletion("resource_property_1.yaml",
      "ApplicationName", "ApplicationVersions", "ConfigurationTemplates",
      "Description", "ResourceLifecycleConfig")
  @Test
  fun testResourceProperty2() = checkBasicCompletion("resource_property_2.yaml",
      "ApplicationName", "ApplicationVersions", "ConfigurationTemplates",
      "Description", "ResourceLifecycleConfig")

  @Test
  fun testProperty1() = checkBasicCompletion("resource_1.yaml",
      "Condition", "CreationPolicy", "DeletionPolicy", "DependsOn",
      "Description", "Metadata", "Properties", "UpdatePolicy", "UpdateReplacePolicy", "Version")

  @Test
  fun testParameterProperty() = checkBasicCompletion("parameter_property.yaml",
      "AllowedPattern", "AllowedValues", "ConstraintDescription",
      "Default", "MaxLength", "MaxValue", "MinLength", "MinValue", "NoEcho")
  @Test
  fun testParameterType() = checkBasicCompletion("parameter_type.yaml",
      "AWS::SSM::Parameter::Value<List<String>>",
      "AWS::SSM::Parameter::Value<String>", "String", "List<String>")
  @Test
  fun testParameterType2() = checkBasicCompletion("parameter_type_2.yaml",
      *CloudFormationConstants.allParameterTypes.toTypedArray())
  @Test
  fun testParameterType3() = checkBasicCompletion("parameter_type_3.yaml")

  @Test
  fun testServerless1() {
    val properties = arrayOf(
      "Architectures", "AssumeRolePolicyDocument", "AutoPublishAlias", "AutoPublishAliasAllProperties",  "AutoPublishCodeSha256", "CodeSigningConfigArn",
      "CapacityProviderConfig", "CodeUri", "DeadLetterQueue", "DeploymentPreference", "Description", "DurableConfig", "Environment", "EphemeralStorage",
      "EventInvokeConfig", "Events", "FileSystemConfigs", "FunctionName", "FunctionScalingConfig", "FunctionUrlConfig", "ImageConfig", "ImageUri",
      "InlineCode", "KmsKeyArn", "Layers", "LoggingConfig", "MemorySize", "PackageType", "PermissionsBoundary", "Policies", "PropagateTags",
      "ProvisionedConcurrencyConfig", "PublishToLatestPublished", "RecursiveLoop", "ReservedConcurrentExecutions", "Role", "RolePath", "RuntimeManagementConfig", "SnapStart", "SourceKMSKeyArn", "Tags", "TenancyConfig",
      "Timeout", "Tracing", "VersionDeletionPolicy", "VersionDescription", "VpcConfig"
    )

    checkBasicCompletion("serverless_1.yaml", *properties)
  }

  @Test
  fun testServerless2() {
    val types = arrayOf(
      "AWS::Serverless::Api",
      "AWS::Serverless::Application",
      "AWS::Serverless::CapacityProvider",
      "AWS::Serverless::Connector",
      "AWS::Serverless::Function",
      "AWS::Serverless::GraphQLApi",
      "AWS::Serverless::HttpApi",
      "AWS::Serverless::LayerVersion",
      "AWS::Serverless::SimpleTable",
      "AWS::Serverless::StateMachine",
      "AWS::EMRServerless::Application",
      "AWS::MWAAServerless::Workflow",
      "AWS::RedshiftServerless::Namespace",
      "AWS::RedshiftServerless::Snapshot",
      "AWS::RedshiftServerless::Workgroup",
      "AWS::OpenSearchServerless::AccessPolicy",
      "AWS::OpenSearchServerless::Collection",
      "AWS::OpenSearchServerless::CollectionGroup",
      "AWS::OpenSearchServerless::Index",
      "AWS::OpenSearchServerless::LifecyclePolicy",
      "AWS::OpenSearchServerless::SecurityConfig",
      "AWS::OpenSearchServerless::SecurityPolicy",
      "AWS::OpenSearchServerless::VpcEndpoint"
    )

    checkBasicCompletion("serverless_2.yaml", *types)
  }

  @Test
  fun testServerless3() {
    checkBasicCompletion("serverless_3.yaml",
                         "AWS::EMRServerless::Application",
                         "AWS::MWAAServerless::Workflow",
                         "AWS::RedshiftServerless::Namespace",
                         "AWS::RedshiftServerless::Snapshot",
                         "AWS::RedshiftServerless::Workgroup",
                         "AWS::OpenSearchServerless::AccessPolicy",
                         "AWS::OpenSearchServerless::Collection",
                         "AWS::OpenSearchServerless::CollectionGroup",
                         "AWS::OpenSearchServerless::Index",
                         "AWS::OpenSearchServerless::LifecyclePolicy",
                         "AWS::OpenSearchServerless::SecurityConfig",
                         "AWS::OpenSearchServerless::SecurityPolicy",
                         "AWS::OpenSearchServerless::VpcEndpoint")
  }

  @Test
  fun testServerlessGraphqlApiPropertiesExcludeLogicalId() {
    myFixture.configureByFile("serverless_graphql_api_properties.yaml")
    myFixture.complete(CompletionType.BASIC, 1)
    val strings = myFixture.lookupElementStrings!!
    assertThat(strings).contains("ApiKeys", "Auth", "Functions", "Resolvers")
    assertThat(strings).doesNotContain("LogicalId")
  }

  private fun checkBasicCompletion(fileName: String, vararg expectedElements: String) {
    myFixture.configureByFiles(fileName)
    myFixture.complete(CompletionType.BASIC, 1)
    val strings = myFixture.lookupElementStrings!!
    assertThat(strings).hasSameElementsAs(expectedElements.asList())
  }

  @BeforeEach
  fun setUp() {
    myFixture.testDataPath = TestUtil.getTestDataPath("completion/yaml")
  }
}
