// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.refactoring

import com.intellij.lang.javascript.psi.ecma6.TypeScriptClass
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.refactoring.rename.HeadlessRenameProcessor
import com.intellij.refactoring.rename.HeadlessRenamePsiElementProcessor
import com.intellij.refactoring.rename.HeadlessRenameResult
import com.intellij.testFramework.junit5.TestApplication
import org.angular2.Angular2Fixture
import org.angular2.TestServiceKinds
import org.angular2.TypeScriptServiceKind
import org.angular2.TypeScriptServiceKind.None
import org.angular2.angular2Fixture
import org.angular2.entities.Angular2EntitiesProvider
import org.angular2.refactoring.Angular2PipeRenameProcessor
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Test

@TestApplication
@TestServiceKinds(None)
class Angular2HeadlessRenameTest(serviceKind: TypeScriptServiceKind) {

  private val angular: Angular2Fixture by angular2Fixture("refactoring/rename", serviceKind)

  @Test
  fun testPipeRenamesItsClassAndFiles() =
    angular.doConfiguredTest(dir = true, dirName = "pipeFromTS2NoStrings", checkResult = true, configureFileName = "foo.pipe.ts") {
      val pipeClass = PsiTreeUtil.findChildOfType(file, TypeScriptClass::class.java)!!
      val pipe = Angular2EntitiesProvider.getPipe(pipeClass)!!.sourceElement
      assertInstanceOf(Angular2PipeRenameProcessor::class.java, HeadlessRenamePsiElementProcessor.processorOf(pipe))

      val planned = HeadlessRenameProcessor.analyze(project, pipe, "bar")
      val plan = assertInstanceOf(HeadlessRenameResult.Planned::class.java, planned)

      assertInstanceOf(HeadlessRenameResult.Applied::class.java, plan.plan.apply())
    }
}
