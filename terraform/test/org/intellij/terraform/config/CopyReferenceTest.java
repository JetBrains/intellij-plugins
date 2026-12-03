// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.terraform.config;

import com.intellij.ide.actions.CopyReferenceAction;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiReference;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import org.intellij.terraform.config.psi.TfElementGenerator;
import org.intellij.terraform.hcl.psi.HCLArray;
import org.intellij.terraform.hcl.psi.HCLBlock;
import org.intellij.terraform.hcl.psi.HCLElementGenerator;
import org.intellij.terraform.hcl.psi.HCLExpression;
import org.intellij.terraform.hcl.psi.HCLObject;
import org.intellij.terraform.hcl.psi.HCLProperty;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.intellij.testFramework.junit5.fixture.FixturesKt.projectFixture;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@TestApplication
public class CopyReferenceTest {
  private static final TestFixture<Project> projectFixture = projectFixture();

  private HCLElementGenerator myElementGenerator;

  @BeforeEach
  public void setUp() {
    myElementGenerator = new TfElementGenerator(projectFixture.get());
  }

  @Test
  public void testResourceDefinitionBlock() throws Exception {
    HCLBlock block = ReadAction.computeBlocking(() -> (HCLBlock) myElementGenerator.createDummyFile("resource 'A' 'B' {}").getFirstChild());
    checkFQN("A.B", block);
  }

  @Test
  public void testResourceUsageInDependsOn() throws Exception {
    PsiFile file = ReadAction.computeBlocking(() -> myElementGenerator.createDummyFile("resource x y {}\nresource a b {depends_on=['x.y']}"));
    HCLBlock[] blocks = PsiTreeUtil.getChildrenOfType(file, HCLBlock.class);
    assertNotNull(blocks);
    HCLObject object = blocks[1].getObject();
    assertNotNull(object);
    HCLProperty property = object.findProperty("depends_on");
    assertNotNull(property);
    HCLArray array = (HCLArray) (property.getValue());
    assertNotNull(array);
    List<HCLExpression> valueList = array.getElements();
    assertNotNull(valueList);
    HCLExpression value = valueList.get(0);
    assertNotNull(value);
    checkFQN("x.y", value);
  }

  @Test
  public void testDataSourceUsageInDependsOn() throws Exception {
    PsiFile file = ReadAction.computeBlocking(() -> myElementGenerator.createDummyFile("data x y {}\nresource a b {depends_on=['data.x.y']}"));
    HCLBlock[] blocks = PsiTreeUtil.getChildrenOfType(file, HCLBlock.class);
    assertNotNull(blocks);
    HCLObject object = blocks[1].getObject();
    assertNotNull(object);
    HCLProperty property = object.findProperty("depends_on");
    assertNotNull(property);
    HCLArray array = (HCLArray) (property.getValue());
    assertNotNull(array);
    List<HCLExpression> valueList = array.getElements();
    assertNotNull(valueList);
    HCLExpression value = valueList.get(0);
    assertNotNull(value);
    checkFQN("data.x.y", value);
  }

  private void checkFQN(String expected, PsiElement element) {
    ReadAction.runBlocking(() -> {
      String fqn = CopyReferenceAction.elementToFqn(element);
      // Emulate logic from CopyReferenceAction which uses Editor internally
      if (fqn == null) {
        PsiReference[] references = element.getReferences();
        for (PsiReference reference : references) {
          PsiElement resolve = reference.resolve();
          if (resolve != null) {
            fqn = CopyReferenceAction.elementToFqn(resolve);
            if (fqn != null) break;
          }
        }
      }
      assertEquals(expected, fqn);
    });
  }
}
