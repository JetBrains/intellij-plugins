// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.config.psi;

import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.util.Pair;
import com.intellij.openapi.util.TextRange;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.util.containers.ContainerUtil;
import org.intellij.terraform.config.model.Types;
import org.intellij.terraform.hcl.psi.HCLBlock;
import org.intellij.terraform.hcl.psi.HCLElementGenerator;
import org.intellij.terraform.hcl.psi.HCLElementGeneratorTest;
import org.intellij.terraform.hcl.psi.HCLObject;
import org.intellij.terraform.hcl.psi.HCLProperty;
import org.intellij.terraform.hcl.psi.HCLStringLiteral;
import org.intellij.terraform.hcl.psi.HCLValue;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@TestApplication
public class TfElementGeneratorTest extends HCLElementGeneratorTest {
  @NotNull
  @Override
  protected HCLElementGenerator createElementGenerator() {
    return new TfElementGenerator(projectFixture.get());
  }

  @Test
  public void testCreateVariable() throws Exception {
    TfElementGenerator generator = (TfElementGenerator) myElementGenerator;
    HCLBlock element = ReadAction.computeBlocking(() -> generator.createVariable("name", Types.INSTANCE.getString(), "\"42\""));
    ReadAction.runBlocking(() -> assertEquals("name", element.getName()));
    HCLObject object = element.getObject();
    assertNotNull(object);
    HCLProperty property = object.findProperty("default");
    assertNotNull(property);
    HCLValue value = (HCLValue) property.getValue();
    assertNotNull(value);
    assertTrue(value instanceof HCLStringLiteral);
    ReadAction.runBlocking(() -> assertEquals("42", ((HCLStringLiteral) value).getValue()));
  }

  @Test
  public void testStringTestFragments() {
    doStringFragmentsTest("literal", "literal");
    doStringFragmentsTest("a${\"b\"}c", "a", "${\\\"b\\\"}", "c");
    doStringFragmentsTest("a%{\"b\"}c", "a", "%{\\\"b\\\"}", "c");
  }

  private void doStringFragmentsTest(String input, String... expected) {
    final HCLStringLiteral element = ReadAction.computeBlocking(() -> myElementGenerator.createStringLiteral(input, '"'));
    final List<Pair<TextRange, String>> fragments = ReadAction.computeBlocking(() -> element.getTextFragments());
    assertEquals(Arrays.asList(expected), ContainerUtil.map(fragments, it -> it.second));
  }
}
