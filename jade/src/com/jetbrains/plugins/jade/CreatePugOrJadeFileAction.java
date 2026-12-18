// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.plugins.jade;

import com.intellij.ide.IdeView;
import com.intellij.ide.actions.CreateFileFromTemplateAction;
import com.intellij.ide.actions.CreateFileFromTemplateDialog;
import com.intellij.jade.icons.JadeIcons;
import com.intellij.javascript.web.JSWebUtil;
import com.intellij.openapi.actionSystem.DataContext;
import com.intellij.openapi.actionSystem.LangDataKeys;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiDirectory;
import com.intellij.util.containers.ContainerUtil;
import com.jetbrains.plugins.jade.psi.JadeFileType;
import org.jetbrains.annotations.NotNull;

import java.util.Set;

final class CreatePugOrJadeFileAction extends CreateFileFromTemplateAction implements DumbAware {

  @Override
  protected boolean isAvailable(@NotNull DataContext dataContext) {
    IdeView view = LangDataKeys.IDE_VIEW.getData(dataContext);
    if (!super.isAvailable(dataContext) || view == null) return false;
    return ContainerUtil.exists(view.getDirectories(),
                                directory -> JSWebUtil.hasFilesOfType(directory.getProject(), JadeFileType.INSTANCE));
  }

  /**
   * The dialog makes a smart pointer to the new file in its project, so it needs the project of the target directory.
   */
  @Override
  protected CreateFileFromTemplateDialog.Builder createDialogBuilder(Project project, DataContext dataContext) {
    IdeView view = LangDataKeys.IDE_VIEW.getData(dataContext);
    Set<Project> projects = view == null ? Set.of() : ContainerUtil.map2Set(view.getDirectories(), PsiDirectory::getProject);
    return super.createDialogBuilder(projects.size() == 1 ? projects.iterator().next() : project, dataContext);
  }

  @Override
  protected void buildDialog(@NotNull Project project, @NotNull PsiDirectory directory,
                             @NotNull CreateFileFromTemplateDialog.Builder builder) {
    builder.setTitle(JadeBundle.message("pug.action.new-file.dialog.title"))
      .addKind(JadeBundle.message("pug.action.new-file.pug"), JadeIcons.Pug, "Pug File")
      .addKind(JadeBundle.message("pug.action.new-file.jade"), JadeIcons.Jade, "Jade File");
  }

  @Override
  protected String getActionName(PsiDirectory directory, @NotNull String newName, String templateName) {
    boolean isJade = newName.endsWith(".jade");
    return JadeBundle.message("pug.action.new-file.name", isJade ? 0 : 1, newName);
  }
}
