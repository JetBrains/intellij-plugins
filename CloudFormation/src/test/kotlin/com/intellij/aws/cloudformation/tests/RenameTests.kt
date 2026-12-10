package com.intellij.aws.cloudformation.tests

import com.intellij.codeInsight.TargetElementUtil
import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.sharedCodeInsightProjectFixture
import com.intellij.refactoring.rename.RenameProcessor
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.runInEdtAndWait
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@TestApplication
class RenameTests {
  companion object {
    private val projectFixture = sharedCodeInsightProjectFixture()
  }

  private val myFixture by sharedCodeInsightFixture(projectFixture)

  @BeforeEach
  fun setUp() {
    myFixture.testDataPath = TestUtil.getTestDataPath("rename")
  }

  @Test
  fun testSimpleEntity() {
    myFixture.configureByFile("simpleEntity.template")
    val element = runReadActionBlocking {
      TargetElementUtil.findTargetElement(
          myFixture.editor, TargetElementUtil.ELEMENT_NAME_ACCEPTED or TargetElementUtil.REFERENCED_ELEMENT_ACCEPTED)!!
    }
    runInEdtAndWait {
      RenameProcessor(myFixture.project, element, "NEW_NAME", false, false).run()
    }
    myFixture.checkResultByFile("simpleEntity.after.template")
  }
}
