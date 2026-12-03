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
import org.intellij.terraform.config.model.getCommonSupertype
import org.intellij.terraform.hcl.psi.HCLProperty
import org.intellij.terraform.hcl.psi.common.BaseExpression
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.fail

@TestApplication
class TfTypesGetCommonSupertypeTest {
  companion object {
    private val projectFixture = projectFixture()
  }

  private val project get() = projectFixture.get()

  @Test
  fun testObjectTypes() {
    doTest("object({x=number})", "object({x=string})", "object({x=number})")
    doTest("object({x=string})", "object({x=string})", "object({x=number})", "object({x=bool})")

    doTest("object({x=number, y=string})",
        "object({x=number, y=string})", "object({x=number, y=string})")
    doTest("object({x=number, y=string})",
        "object({x=number, y=string})", "object({x=number})")
    doTest("object({x=number, y=string})",
        "object({x=number})", "object({x=number, y=string})")
    doTest("object({x=number, y=string})",
        "object({x=number, y=string})", "object({y=string})")
    doTest("object({x=number, y=string})",
        "object({y=string})", "object({x=number, y=string})")
  }

  @Test
  fun testMapAndObjectTypes() {
    doTest("map(number)",
        "object({x=number})", "map(number)")

    doTest("map(object({a=number, b=string}))",
        "map(object({a=number, b=string}))",
        "object({x=object({a=number}), y=object({a=number})})")
  }

  @Test
  fun testOptionalTypes() {
    doTest("number",
        "optional(number)", "number")
    doTest("object({x=number, y=optional(number)})",
        "object({x=number, y=optional(number)})", "object({x=number})")
    doTest("object({x=number, y=number})",
        "object({x=number, y=optional(number)})", "object({x=number, y=number})")
  }

  private fun doTest(expected: String, vararg from: String) {
    val actual = getCommonSupertype(from.toList().map { getTypeFromString(it) })
    assertEquals(getTypeFromString(expected), actual)
  }

  private fun getTypeFromString(input: String): HclType {
    val validator: TypeSpecificationValidator = object : TypeSpecificationValidator(null, true, true) {
      override fun error(element: PsiElement, description: String, range: TextRange?): HclType? {
        fail("Error at element '" + element.text + "': " + description)
        return null
      }
    }
    val text = "x=$input"
    val psiFile = runReadActionBlocking { PsiFileFactory.getInstance(project).createFileFromText("a.tf", TerraformFileType, text) }
    assertEquals(TerraformLanguage, psiFile.language)
    val root = psiFile.firstChild
    assertNotNull(root)
    assertInstanceOf(HCLProperty::class.java, root)
    val value = (root as HCLProperty).value
    assertNotNull(value)
    assertInstanceOf(BaseExpression::class.java, value)
    val type = validator.getType(value!!)
    assertNotNull(type)
    return type!!
  }
}