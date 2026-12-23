package com.intellij.lang.javascript.psi.ecmal4.impl;

import com.intellij.lang.ASTNode;
import com.intellij.lang.Language;
import com.intellij.lang.actionscript.psi.ActionScriptPsiImplUtil;
import com.intellij.lang.javascript.dialects.JSDialectSpecificHandlersFactory;
import com.intellij.lang.javascript.flex.FlexSupportLoader;
import com.intellij.lang.javascript.index.JSPackageIndexInfo;
import com.intellij.lang.javascript.index.JSPackageIndexSupport;
import com.intellij.lang.javascript.index.PackageElementsProcessor;
import com.intellij.lang.javascript.psi.JSNamespace;
import com.intellij.lang.javascript.psi.JSQualifiedName;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.ecmal4.JSPackage;
import com.intellij.lang.javascript.psi.ecmal4.JSPackageStatement;
import com.intellij.lang.javascript.psi.impl.JSPsiImplUtils;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.JSResolveProcessorEx;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.lang.javascript.psi.types.JSContext;
import com.intellij.lang.javascript.psi.types.JSNamedTypeFactory;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.TextRange;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiDirectory;
import com.intellij.psi.PsiDirectoryContainer;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiManager;
import com.intellij.psi.ResolveState;
import com.intellij.psi.impl.PsiElementBase;
import com.intellij.psi.scope.PsiScopeProcessor;
import com.intellij.psi.search.GlobalSearchScope;
import com.intellij.ui.IconManager;
import com.intellij.ui.PlatformIcons;
import com.intellij.util.IncorrectOperationException;
import org.jetbrains.annotations.NonNls;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.Icon;
import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.Set;

public final class JSPackageWrapper extends PsiElementBase implements JSPackage {
  private final String name;
  private final Project project;
  private final GlobalSearchScope scope;

  public JSPackageWrapper(String _name, Project _project, GlobalSearchScope _scope) {
    name = _name;
    project = _project;
    scope = _scope;
  }

  @Override
  public String getName() {
    return name.substring(name.lastIndexOf('.') + 1);
  }

  @Override
  public String getQualifiedName() {
    return name;
  }

  @Override
  public @Nullable JSQualifiedName getNamespace() {
    return JSPsiImplUtils.buildNamespaceFromQualifiedName(this);
  }

  @Override
  public boolean isNamespaceExplicitlyDeclared() {
    return true;
  }

  @Override
  public PsiElement setName(@NonNls @NotNull String newName) throws IncorrectOperationException {
    int index = name.lastIndexOf('.');
    final Set<VirtualFile> filesToUpdate = new LinkedHashSet<>();

    JSPackageIndexSupport.getInstance().processElementsInScope(index == -1 ? "":name.substring(0, index), name.substring(index + 1), new PackageElementsProcessor() {
      @Override
      public boolean process(VirtualFile file, @NotNull String name, JSPackageIndexInfo.Kind kind, boolean isPublic) {
        if (kind != JSPackageIndexInfo.Kind.PACKAGE) return true;
        String expectedPackageNameFromFile = JSResolveUtil.getExpectedPackageNameFromFile(file, project);

        if (expectedPackageNameFromFile == null || expectedPackageNameFromFile.length() < name.length()) {
          return true; // optimization
        }

        while(expectedPackageNameFromFile != null && !expectedPackageNameFromFile.equals(name)) {
          file = file.getParent();
          expectedPackageNameFromFile = JSResolveUtil.getExpectedPackageNameFromFile(file, project);
          if (file == null) expectedPackageNameFromFile = null;
        }

        if (expectedPackageNameFromFile != null) {
          filesToUpdate.add(file);
        }

        return true;
      }
    }, scope, project);

    for (VirtualFile file : filesToUpdate) {
      try {
        ActionScriptPsiImplUtil.doRenameParentDirectoryIfNeeded(file, newName, this);
      }
      catch (IOException ex) {
        throw new IncorrectOperationException("rename of js package failed", ex);
      }
    }

    String newPackageName = ActionScriptResolveUtil.buildQualifiedName(index != -1 ? name.substring(0, index) : "", newName);
    return new JSPackageWrapper(newPackageName, project, scope);
  }

  @Override
  public PsiElement getNameIdentifier() {
    return null;
  }

  @Override
  public @NotNull Language getLanguage() {
    return FlexSupportLoader.ECMA_SCRIPT_L4;
  }

  @Override
  public PsiElement @NotNull [] getChildren() {
    return PsiElement.EMPTY_ARRAY;
  }

  @Override
  public PsiElement getParent() {
    //int dotPos = name.lastIndexOf('.');
    //if (dotPos == -1) return null;
    //return new JSPackageWrapper(name.substring(0, dotPos), project, scope);
    return null;
  }

  @Override
  public PsiFile getContainingFile() {
    return null;
  }

  @Override
  public PsiElement getFirstChild() {
    return null;
  }

  @Override
  public boolean isValid() {
    return true;
  }

  @Override
  public PsiElement getLastChild() {
    return null;
  }

  @Override
  public PsiElement getNextSibling() {
    return null;
  }

  @Override
  public PsiElement getPrevSibling() {
    return null;
  }

  @Override
  public TextRange getTextRange() {
    return null;
  }

  @Override
  public int getStartOffsetInParent() {
    return 0;
  }

  @Override
  public @NotNull Project getProject() {
    return project;
  }

  @Override
  public int getTextLength() {
    return 0;
  }

  @Override
  public PsiElement findElementAt(final int offset) {
    return null;
  }

  @Override
  public int getTextOffset() {
    return 0;
  }

  @Override
  public String getText() {
    return null;
  }

  @Override
  public char @NotNull [] textToCharArray() {
    return new char[0];
  }

  @Override
  public boolean textContains(final char c) {
    return false;
  }

  @Override
  public ASTNode getNode() {
    return null;
  }

  @Override
  public ASTNode findNameIdentifier() {
    return null;
  }

  @Override
  public @NotNull GlobalSearchScope getResolveScope() {
    return scope;
  }

  @Override
  public boolean processDeclarations(final @NotNull PsiScopeProcessor processor,
                                     final @NotNull ResolveState state,
                                     PsiElement lastParent,
                                     final @NotNull PsiElement place) {
    String name = ((JSResolveProcessorEx)processor).getName();
    final Set<String> classQNames = new LinkedHashSet<>();
    boolean b =
      JSPackageIndexSupport.getInstance().processElementsInScope(this.name, name, new PackageElementsProcessor() {
        @Override
        public boolean process(VirtualFile file, @NotNull String name, JSPackageIndexInfo.Kind kind, boolean isPublic) {
          String qName = ActionScriptResolveUtil.buildQualifiedName(JSPackageWrapper.this.name, name);
          if (kind != JSPackageIndexInfo.Kind.PACKAGE) {
            classQNames.add(qName);
            return true;
          }
          return processor.execute(new JSPackageWrapper(qName, project, scope), state);
        }
      }, scope, project);
    if (b) {
      final JSDialectSpecificHandlersFactory factory = JSDialectSpecificHandlersFactory.forLanguage(FlexSupportLoader.ECMA_SCRIPT_L4);
      for(String qName:classQNames) {
        PsiElement clazz = factory.getClassResolver().findClassByQName(qName, place);
        if (clazz != null && !processor.execute(clazz, state)) {
          b = false;
          break;
        }
      }
    }
    if (b && name != null) {
      PsiElement byQName = JSDialectSpecificHandlersFactory.forLanguage(FlexSupportLoader.ECMA_SCRIPT_L4).getClassResolver()
        .findClassByQName(ActionScriptResolveUtil.buildQualifiedName(this.name, name), scope);
      if (byQName != null) return processor.execute(byQName, ResolveState.initial());
    }
    return b;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;

    JSPackageWrapper that = (JSPackageWrapper)o;

    if (name != null ? !name.equals(that.name) : that.name != null) return false;
    if (project != null ? !project.equals(that.project) : that.project != null) return false;
    if (scope != null ? !scope.equals(that.scope) : that.scope != null) return false;

    return true;
  }

  @Override
  public int hashCode() {
    int result = name != null ? name.hashCode() : 0;
    result = 31 * result + (project != null ? project.hashCode() : 0);
    result = 31 * result + (scope != null ? scope.hashCode() : 0);
    return result;
  }

  @Override
  public PsiManager getManager() {
    return PsiManager.getInstance(project);
  }

  @Override
  public boolean isEquivalentTo(PsiElement another) {
    return isPackageReferenceOfSomeForm(name, project, scope, another);
  }

  static boolean isPackageReferenceOfSomeForm(String name, Project project, GlobalSearchScope scope, PsiElement another) {
    if (name == null) name = "";
    if (another instanceof JSPackageWrapper wrapper) return name.equals(wrapper.name);
    if (another instanceof JSPackageStatement statement) return name.equals(statement.getQualifiedName());
    if (another instanceof PsiDirectoryContainer container) {
      for(PsiDirectory dir: container.getDirectories(scope)) {
        if (name.equals(JSResolveUtil.getExpectedPackageNameFromFile(dir.getVirtualFile(), project))) {
          return true;
        }
      }
    }
    return false;
  }

  @Override
  public boolean isWritable() {
    return true;
  }

  @Override
  public Icon getIcon(int flags) {
    return IconManager.getInstance().getPlatformIcon(PlatformIcons.Package);
  }

  @Override
  public @NotNull JSContext getJSContext() {
    return JSContext.UNKNOWN;
  }

  @Override
  public @NotNull JSAttributeList.AccessType getAccessType() {
    return JSAttributeList.AccessType.PACKAGE_LOCAL;
  }

  @Override
  public boolean isDeprecated() {
    return false;
  }

  @Override
  public @NotNull ClassOrInterface isClassOrInterface() {
    return ClassOrInterface.NONE;
  }

  @Override
  public @NotNull JSNamespace getJSNamespace() {
    return JSNamedTypeFactory.buildJSNamespace(this);
  }
}
