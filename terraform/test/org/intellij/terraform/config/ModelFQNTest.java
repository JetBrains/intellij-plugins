// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.config;

import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.intellij.terraform.config.psi.TfElementGenerator;
import org.intellij.terraform.hcl.navigation.HCLQualifiedNameProvider;
import org.intellij.terraform.hcl.psi.HCLBlock;
import org.intellij.terraform.hcl.psi.HCLElementGenerator;
import org.intellij.terraform.hcl.psi.HCLObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static com.intellij.testFramework.junit5.fixture.FixturesKt.projectFixture;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@TestApplication
public class ModelFQNTest {
  private static final TestFixture<Project> projectFixture = projectFixture();

  private HCLElementGenerator myElementGenerator;

  @BeforeEach
  public void setUp() {
    myElementGenerator = new TfElementGenerator(projectFixture.get());
  }

  @Test
  public void testResourceDefinitionBlock() throws Exception {
    HCLBlock block = ReadAction.computeBlocking(() -> (HCLBlock) myElementGenerator.createDummyFile("resource 'A' 'B' {}").getFirstChild());
    checkFQN("resource.A", block);
  }

  @Test
  public void testDataSourceDefinitionBlock() throws Exception {
    HCLBlock block = ReadAction.computeBlocking(() -> (HCLBlock) myElementGenerator.createDummyFile("data 'A' 'B' {}").getFirstChild());
    checkFQN("data.A", block);
  }

  @Test
  public void testProviderDefinitionBlock() throws Exception {
    HCLBlock block = ReadAction.computeBlocking(() -> (HCLBlock) myElementGenerator.createDummyFile("provider 'X' {}").getFirstChild());
    checkFQN("provider.X", block);
  }

  @Test
  public void testDataSourceInnerBlock() throws Exception {
    PsiFile file = ReadAction.computeBlocking(() -> myElementGenerator.createDummyFile("""
                                                        data "consul_keys" "demo" {
                                                          var {
                                                          }
                                                        }
                                                        """));
    HCLBlock[] blocks = PsiTreeUtil.getChildrenOfType(file, HCLBlock.class);
    assertNotNull(blocks);
    HCLObject object = blocks[0].getObject();
    assertNotNull(object);
    HCLBlock vars = PsiTreeUtil.getChildOfType(object, HCLBlock.class);
    assertNotNull(vars);
    checkFQN("data.consul_keys.var", vars);
  }

  private void checkFQN(String expected, PsiElement element) {
    String fqn = ReadAction.computeBlocking(() -> HCLQualifiedNameProvider.Companion.getQualifiedModelName(element));
    assertEquals(expected, fqn);
  }
}
