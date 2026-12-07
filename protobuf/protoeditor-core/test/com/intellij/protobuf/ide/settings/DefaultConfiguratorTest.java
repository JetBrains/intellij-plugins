/*
 * Copyright 2019 Google LLC
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.intellij.protobuf.ide.settings;

import com.intellij.openapi.application.WriteAction;
import com.intellij.openapi.fileEditor.impl.LoadTextUtil;
import com.intellij.openapi.module.EmptyModuleType;
import com.intellij.openapi.module.Module;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.roots.ContentEntry;
import com.intellij.openapi.roots.ModifiableRootModel;
import com.intellij.openapi.roots.ModuleRootManager;
import com.intellij.openapi.vfs.VfsUtil;
import com.intellij.openapi.vfs.VfsUtilCore;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.openapi.vfs.VirtualFileManager;
import com.intellij.protobuf.ide.settings.PbProjectSettings.ImportPathEntry;
import com.intellij.testFramework.junit5.TestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import com.intellij.util.containers.ContainerUtil;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Path;

import static com.google.common.truth.Truth.assertThat;
import static com.intellij.platform.testFramework.junit5.codeInsight.fixture.CodeInsightFixtureKt.sharedCodeInsightProjectFixture;
import static com.intellij.protobuf.TestUtils.notNull;
import static com.intellij.testFramework.junit5.fixture.FixturesKt.moduleFixture;
import static com.intellij.testFramework.junit5.fixture.FixturesKt.tempPathFixture;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@TestApplication
public class DefaultConfiguratorTest {
  private static final TestFixture<Project> projectFixture = sharedCodeInsightProjectFixture();
  private static final TestFixture<Module> module1Fixture = moduleFixture(projectFixture, "module1", EmptyModuleType.EMPTY_MODULE);
  private static final TestFixture<Module> module2Fixture = moduleFixture(projectFixture, "module2", EmptyModuleType.EMPTY_MODULE);

  private final TestFixture<Path> rootFixture = tempPathFixture();

  @Test
  public void testConfigure() {
    // A project with two modules and a total of 3 roots.
    File projectDir = rootFixture.get().toFile();

    Project project = projectFixture.get();
    Module module1 = module1Fixture.get();
    Module module2 = module2Fixture.get();

    File module1Root1 = new File(projectDir, "module1Root1");
    File module1Root1Src1 = new File(module1Root1, "src1");
    File module1Root1Src2 = new File(module1Root1, "src2");
    File module2Root1 = new File(projectDir, "module2Root1");
    File module2Root1Src1 = new File(module2Root1, "src1");
    assertTrue(module1Root1Src1.mkdirs());
    assertTrue(module1Root1Src2.mkdirs());
    assertTrue(module2Root1Src1.mkdirs());

    WriteAction.runAndWait(
      () -> {
        ModifiableRootModel model1 =
          ModuleRootManager.getInstance(module1).getModifiableModel();
        ModifiableRootModel model2 =
          ModuleRootManager.getInstance(module2).getModifiableModel();
        ContentEntry entry = model1.addContentEntry(notNull(VfsUtil.findFileByIoFile(module1Root1, true)));
        entry.addSourceFolder(entry.getUrl() + "/src1", false);
        entry.addSourceFolder(entry.getUrl() + "/src2", false);
        model1.commit();
        entry = model2.addContentEntry(notNull(VfsUtil.findFileByIoFile(module2Root1, true)));
        entry.addSourceFolder(entry.getUrl() + "/src1", false);
        model2.commit();
      });

    PbProjectSettings settings = PbProjectSettings.getInstance(project);
    // The default project's directory exists in some temp path that shouldn't descend from
    // /google3/.
    settings.setIncludeContentRoots(true);
    settings.setDescriptorPath(
      ContainerUtil.getFirstItem(PbImportPathsConfiguration.getDescriptorPathSuggestions(project)));
    assertNotNull(settings);

    assertEquals("google/protobuf/descriptor.proto", settings.getDescriptorPath());
    assertThat(PbImportPathsConfiguration.computeDeterministicImportPathsStream(project, settings).toList())
      .containsAllOf(
        new ImportPathEntry(VfsUtilCore.pathToUrl(module1Root1Src1.getPath()), ""),
        new ImportPathEntry(VfsUtilCore.pathToUrl(module1Root1Src2.getPath()), ""),
        new ImportPathEntry(VfsUtilCore.pathToUrl(module2Root1Src1.getPath()), ""));
  }

  @Test
  public void testGetDescriptorPathSuggestions() {
    assertThat(PbImportPathsConfiguration.getDescriptorPathSuggestions(projectFixture.get()))
      .contains("google/protobuf/descriptor.proto");
  }

  @Test
  public void testBuiltInDescriptor() {
    ImportPathEntry includeEntry = PbImportPathsConfiguration.getBuiltInIncludeEntry();
    assertNotNull(includeEntry);
    assertEquals("", includeEntry.getPrefix());
    VirtualFile descriptorDir =
      VirtualFileManager.getInstance().findFileByUrl(includeEntry.getLocation());
    assertNotNull(descriptorDir);

    String extractedDescriptorPath = includeEntry.getLocation() + "/google/protobuf/descriptor.proto";
    VirtualFile file = VirtualFileManager.getInstance().findFileByUrl(extractedDescriptorPath);
    assertNotNull(file);
    assertTrue(file.exists());
    String text = LoadTextUtil.loadText(file).toString();
    // Simple check to make sure it's a descriptor.
    assertTrue(text.contains("FileOptions"));
  }
}
