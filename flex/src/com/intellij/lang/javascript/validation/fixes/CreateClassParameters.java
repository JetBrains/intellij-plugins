package com.intellij.lang.javascript.validation.fixes;

import com.intellij.psi.PsiDirectory;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Map;

public interface CreateClassParameters {
  String getClassName();

  String getPackageName();

  String getTemplateName();

  PsiDirectory getTargetDirectory();

  @Nullable
  String getSuperclassFqn();

  Collection<String> getInterfacesFqns();

  Map<String, String> getTemplateAttributes();
}
