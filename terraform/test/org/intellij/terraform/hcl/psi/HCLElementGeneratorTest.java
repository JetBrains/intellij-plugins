// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.hcl.psi;

import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Pair;
import com.intellij.openapi.util.TextRange;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.intellij.testFramework.junit5.fixture.FixturesKt.projectFixture;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@TestApplication
public class HCLElementGeneratorTest {
  protected static final TestFixture<Project> projectFixture = projectFixture();

  protected HCLElementGenerator myElementGenerator;

  @BeforeEach
  public void setUp() {
    myElementGenerator = createElementGenerator();
  }

  @NotNull
  protected HCLElementGenerator createElementGenerator() {
    return new HCLElementGenerator(projectFixture.get());
  }


  @Test
  public void testCreateIdentifier() throws Exception {
    final HCLIdentifier element = ReadAction.computeBlocking(() -> myElementGenerator.createIdentifier("id"));
    assertEquals("id", element.getId());
    assertEquals("id", element.getName());
  }

  @Test
  public void testCreateStringLiteral() throws Exception {
    final HCLStringLiteral element = ReadAction.computeBlocking(() -> myElementGenerator.createStringLiteral("literal", '"'));
    ReadAction.runBlocking(() -> {
      assertEquals("literal", element.getValue());
      assertEquals("literal", element.getName());
    });
    final List<Pair<TextRange, String>> fragments = ReadAction.computeBlocking(() -> element.getTextFragments());
    assertEquals(1, fragments.size());
    assertEquals("literal", fragments.iterator().next().second);
  }

  @Test
  public void testCreateProperty() throws Exception {
    final HCLProperty element = ReadAction.computeBlocking(() -> myElementGenerator.createProperty("n", "'v'"));
    assertEquals("n", element.getName());
    final HCLValue value = (HCLValue) element.getValue();
    assertNotNull(value);
    assertTrue(value instanceof HCLStringLiteral);
    HCLStringLiteral literal = (HCLStringLiteral) value;
    ReadAction.runBlocking(() -> assertEquals("v", literal.getValue()));
  }

  @Test
  public void testCreateStringValue() throws Exception {
    HCLValue element = ReadAction.computeBlocking(() -> myElementGenerator.createValue("'v'"));
//    assertEquals("v", element.getName());
    assertTrue(element instanceof HCLStringLiteral);
    HCLStringLiteral literal = (HCLStringLiteral) element;
    ReadAction.runBlocking(() -> assertEquals("v", literal.getValue()));

  }

  @Test
  public void testCreateIdentifierValue() throws Exception {
    HCLValue element = ReadAction.computeBlocking(() -> myElementGenerator.createValue("id"));
    assertTrue(element instanceof HCLIdentifier);
    assertEquals("id", ((HCLIdentifier) element).getId());
  }

  @Test
  public void testCreateBooleanValue() throws Exception {
    ReadAction.runBlocking(() -> {
      HCLValue element = myElementGenerator.createValue("true");
      assertTrue(element instanceof HCLBooleanLiteral);
      assertTrue(((HCLBooleanLiteral) element).getValue());
      element = myElementGenerator.createValue("false");
      assertTrue(element instanceof HCLBooleanLiteral);
      assertFalse(((HCLBooleanLiteral) element).getValue());
    });
  }

  @Test
  public void testCreateNumericalValue() throws Exception {
    ReadAction.runBlocking(() -> {
      HCLValue element = myElementGenerator.createValue("42");
      assertTrue(element instanceof HCLNumberLiteral);
      Number value = ((HCLNumberLiteral) element).getValue();
      assertInstanceOf(Integer.class, value);
      assertEquals(42, value);
      element = myElementGenerator.createValue("42.0");
      assertTrue(element instanceof HCLNumberLiteral);
      value = ((HCLNumberLiteral) element).getValue();
      assertInstanceOf(Double.class, value);
      assertEquals(42.0, value);
    });
  }

  @Test
  public void testCreateObject() throws Exception {
    final HCLObject element = ReadAction.computeBlocking(() -> myElementGenerator.createObject("a=1"));
    final HCLProperty property = element.findProperty("a");
    assertNotNull(property);
    assertEquals("a", property.getName());
  }

  @Test
  public void testCreateBlock() throws Exception {
    ReadAction.runBlocking(() -> {
      HCLBlock element;
      element = myElementGenerator.createBlock("bbb");
      assertEquals("bbb", element.getName());
      assertEquals(1, element.getNameElements().length);
      assertInstanceOf(HCLIdentifier.class, element.getNameIdentifier());
      element = myElementGenerator.createBlock("b-b");
      assertEquals("b-b", element.getName());
      assertEquals(1, element.getNameElements().length);
      assertInstanceOf(HCLStringLiteral.class, element.getNameIdentifier());
      element = myElementGenerator.createBlock("0b");
      assertEquals("0b", element.getName());
      assertEquals(1, element.getNameElements().length);
      assertInstanceOf(HCLStringLiteral.class, element.getNameIdentifier());
    });
  }

  @Test
  public void testCreatePropertyKey() throws Exception {
    ReadAction.runBlocking(() -> {
      HCLExpression element;
      element = myElementGenerator.createPropertyKey("id.b");
      assertInstanceOf(HCLSelectExpression.class, element);
      assertEquals("id.b", element.getText());
      element = myElementGenerator.createPropertyKey("id");
      assertInstanceOf(HCLIdentifier.class, element);
      assertEquals("id", element.getText());
      element = myElementGenerator.createPropertyKey("\"id\"");
      assertInstanceOf(HCLStringLiteral.class, element);
      assertEquals("\"id\"", element.getText());
    });
  }

//  public void testCreateHereDocLines() throws Exception {
//    final List<String> strings = Arrays.asList("A", "B", "C");
//    final List<HCLHeredocLine> lines = myElementGenerator.createHeredocLines(strings);
//    assertNotNull(lines);
//    List<String> actual = new ArrayList<String>(lines.size());
//    for (HCLHeredocLine line : lines) {
//      actual.add(StringUtil.trimEnd(line.getValue(), "\n"));
//    }
//    assertOrderedEquals(actual, strings);
//  }

//  public void testCreateHereDocLine() throws Exception {
//    final HCLHeredocLine line = myElementGenerator.createHeredocLine("ABC");
//    assertNotNull(line);
//    assertEquals("ABC" + "\n", line.getValue());
//  }

//  public void testCreate() throws Exception {
//  }
}
