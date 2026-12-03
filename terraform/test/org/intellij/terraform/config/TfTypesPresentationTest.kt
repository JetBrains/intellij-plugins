// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.config

import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFileFactory
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.projectFixture
import org.intellij.terraform.config.inspection.TypeSpecificationValidator
import org.intellij.terraform.config.model.HclType
import org.intellij.terraform.config.model.ListType
import org.intellij.terraform.config.model.MapType
import org.intellij.terraform.config.model.ObjectType
import org.intellij.terraform.config.model.SetType
import org.intellij.terraform.config.model.TupleType
import org.intellij.terraform.config.model.Types
import org.intellij.terraform.hcl.psi.HCLProperty
import org.intellij.terraform.hcl.psi.common.BaseExpression
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.fail

@TestApplication
class TfTypesPresentationTest {
  companion object {
    private val projectFixture = projectFixture()
  }

  private val project get() = projectFixture.get()
  @Test
  fun testPrimitiveTypes() {
    doTest(Types.Number, "number")
    doTest(Types.Boolean, "bool")
  }

  @Test
  fun testComplex() {
    doTest(ListType(null), "list")
    doTest(ListType(Types.Any), "list(any)")
    doTest(ListType(Types.Number), "list(number)")
    doTest(ListType(ListType(Types.Number)), "list(list(number))")

    doTest(SetType(null), "set")
    doTest(SetType(Types.Any), "set(any)")
    doTest(SetType(Types.Number), "set(number)")
    doTest(SetType(SetType(Types.Number)), "set(set(number))")

    doTest(MapType(null), "map")
    doTest(MapType(Types.Any), "map(any)")
    doTest(MapType(Types.Number), "map(number)")
    doTest(MapType(MapType(Types.Number)), "map(map(number))")

    doTest(TupleType(listOf()), "tuple([])")
    doTest(TupleType(listOf(Types.Any)), "tuple([any])")
    doTest(TupleType(listOf(Types.Number)), "tuple([number])")
    doTest(TupleType(listOf(Types.Number, Types.Number)), "tuple([number, number])")

    doTest(ObjectType(emptyMap()), "object")
    doTest(ObjectType(mapOf("a" to Types.Any)), "object({a=any})")
  }

  private fun doTest(type: HclType, expected: String) {
    assertEquals(expected, type.presentableText)
    val validator: TypeSpecificationValidator = object : TypeSpecificationValidator(null, true, true) {
      override fun error(element: PsiElement, description: String, range: TextRange?): HclType? {
        fail("Error at element '" + element.text + "': " + description)
        return null
      }
    }
    val text = "x=$expected"
    val psiFile = runReadActionBlocking { PsiFileFactory.getInstance(project).createFileFromText("a.tf", TerraformFileType, text) }
    assertEquals(TerraformLanguage, psiFile.language)
    val root = psiFile.firstChild
    assertNotNull(root)
    assertInstanceOf(HCLProperty::class.java, root)
    val value = (root as HCLProperty).value
    assertNotNull(value)
    assertInstanceOf(BaseExpression::class.java, value)
    validator.getType(value!!)
  }
}