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
package com.intellij.protobuf.lang.resolve;

import com.intellij.openapi.module.Module;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.protobuf.lang.psi.PbFile;
import com.intellij.protobuf.lang.resolve.FileResolveProvider.ChildEntry;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiManager;
import com.intellij.psi.search.GlobalSearchScope;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/** A helper class for finding files given path names. */
public final class PbFileResolver {

  public static @NotNull List<PbFile> findFilesForContext(
      @NotNull String path, @NotNull PsiElement context) {
    if (!isValidImportPath(path)) {
      return Collections.emptyList();
    }
    return findFiles(context.getProject(), getProviders(context), (provider) -> provider.findFile(path, context));
  }

  public static @NotNull List<PbFile> findFilesInModule(@NotNull String path, @NotNull Module module) {
    if (!isValidImportPath(path)) {
      return Collections.emptyList();
    }
    return findFiles(module.getProject(), getProviders(module.getProject()), (provider) -> provider.findFile(path, module));
  }

  public static @NotNull List<PbFile> findFilesInProject(@NotNull String path, @NotNull Project project) {
    if (!isValidImportPath(path)) {
      return Collections.emptyList();
    }
    return findFiles(project, getProviders(project), (provider) -> provider.findFile(path, project));
  }

  public static @NotNull Collection<ChildEntry> getChildNamesForContext(
      @NotNull String path, @NotNull PsiElement context) {
    if (!isValidImportPath(path)) {
      return Collections.emptyList();
    }
    return getChildEntries(getProviders(context), provider -> provider.getChildEntries(path, context));
  }

  public static @NotNull Collection<ChildEntry> getChildNamesInModule(
      @NotNull String path, @NotNull Module module) {
    if (!isValidImportPath(path)) {
      return Collections.emptyList();
    }
    return getChildEntries(getProviders(module.getProject()), provider -> provider.getChildEntries(path, module));
  }

  public static @NotNull Collection<ChildEntry> getChildNamesInProject(
      @NotNull String path, @NotNull Project project) {
    if (!isValidImportPath(path)) {
      return Collections.emptyList();
    }
    return getChildEntries(getProviders(project), provider -> provider.getChildEntries(path, project));
  }

  public static boolean isValidImportPath(@NotNull String path) {
    return !(path.contains("//")
        || path.contains("\\")
        || path.contains("/./")
        || path.contains("/../")
        || path.startsWith("./")
        || path.startsWith("../")
        || path.endsWith("/.")
        || path.endsWith("/..")
        || path.equals(".")
        || path.equals(".."));
  }

  static @NotNull FileResolveProvider @NotNull[] getProviders(@NotNull Project project) {
    return FileResolveProvider.EP_NAME.getExtensions(project);
  }

  private static @NotNull FileResolveProvider @NotNull[] getProviders(@NotNull PsiElement context) {
    var providers = getProviders(context.getProject());
    var owners = Arrays.stream(providers)
      .filter(provider -> provider.ownsContext(context))
      .toArray(FileResolveProvider[]::new);
    return owners.length == 0 ? providers : owners;
  }

  static GlobalSearchScope getUnionScope(@NotNull Project project) {
    GlobalSearchScope scope = GlobalSearchScope.EMPTY_SCOPE;
    for (FileResolveProvider provider : getProviders(project)) {
      scope = scope.union(provider.getSearchScope(project));
    }
    return scope;
  }

  private static @NotNull List<PbFile> findFiles(
      Project project, FileResolveProvider[] providers, Function<FileResolveProvider, VirtualFile> fn) {
    Set<PbFile> results = new LinkedHashSet<>();
    Set<PbFile> authoritativeResults = new LinkedHashSet<>();

    for (FileResolveProvider provider : providers) {
      PbFile pbFile = findPbFile(project, fn.apply(provider));
      if (pbFile == null) {
        continue;
      }
      results.add(pbFile);
      if (provider.isAuthoritative(project)) {
        authoritativeResults.add(pbFile);
      }
    }
    return new ArrayList<>(authoritativeResults.isEmpty() ? results : authoritativeResults);
  }

  private static @Nullable PbFile findPbFile(@NotNull Project project, @Nullable VirtualFile file) {
    if (file == null || !file.exists()) {
      return null;
    }
    return PsiManager.getInstance(project).findFile(file) instanceof PbFile pbFile ? pbFile : null;
  }

  private static @NotNull Collection<ChildEntry> getChildEntries(
      FileResolveProvider[] providers, Function<FileResolveProvider, Collection<ChildEntry>> fn) {
    Set<ChildEntry> results = new LinkedHashSet<>();

    for (FileResolveProvider provider : providers) {
      results.addAll(fn.apply(provider));
    }
    return results;
  }
}
