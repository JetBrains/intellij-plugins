package com.intellij.aws.cloudformation.tests

import com.intellij.testFramework.junit5.TestApplication

@TestApplication
class ServerlessExamplesTests : BaseInspectionTestCase("serverless-application-model/src")