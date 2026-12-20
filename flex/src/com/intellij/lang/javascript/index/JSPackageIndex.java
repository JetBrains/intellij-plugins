package com.intellij.lang.javascript.index;

import com.intellij.lang.javascript.ActionScriptFileType;
import com.intellij.lang.javascript.flex.FlexSupportLoader;
import com.intellij.lang.javascript.flex.JSResolveHelper;
import com.intellij.lang.javascript.psi.ecmal4.JSAttributeList;
import com.intellij.lang.javascript.psi.resolve.ActionScriptResolveUtil;
import com.intellij.lang.javascript.psi.resolve.JSResolveUtil;
import com.intellij.lang.javascript.psi.stubs.JSAttributeListStub;
import com.intellij.lang.javascript.psi.stubs.JSAttributeNameValuePairStub;
import com.intellij.lang.javascript.psi.stubs.JSAttributeStub;
import com.intellij.lang.javascript.psi.stubs.JSClassStub;
import com.intellij.lang.javascript.psi.stubs.JSDefinitionExpressionStub;
import com.intellij.lang.javascript.psi.stubs.JSFunctionExpressionStub;
import com.intellij.lang.javascript.psi.stubs.JSFunctionStub;
import com.intellij.lang.javascript.psi.stubs.JSNamespaceDeclarationStub;
import com.intellij.lang.javascript.psi.stubs.JSPackageStatementStub;
import com.intellij.lang.javascript.psi.stubs.JSParameterStub;
import com.intellij.lang.javascript.psi.stubs.JSPropertyStub;
import com.intellij.lang.javascript.psi.stubs.JSQualifiedStub;
import com.intellij.lang.javascript.psi.stubs.JSVarStatementStub;
import com.intellij.lang.javascript.psi.stubs.JSVariableStub;
import com.intellij.openapi.fileTypes.FileType;
import com.intellij.openapi.fileTypes.FileTypeRegistry;
import com.intellij.openapi.fileTypes.UnknownFileType;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.NullableLazyValue;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.openapi.vfs.StandardFileSystems;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.search.GlobalSearchScope;
import com.intellij.psi.stubs.PsiFileStub;
import com.intellij.psi.stubs.Stub;
import com.intellij.psi.stubs.StubElement;
import com.intellij.psi.stubs.StubTree;
import com.intellij.psi.stubs.StubTreeBuilder;
import com.intellij.util.Processor;
import com.intellij.util.SmartList;
import com.intellij.util.containers.ContainerUtil;
import com.intellij.util.indexing.DataIndexer;
import com.intellij.util.indexing.DefaultFileTypeSpecificInputFilter;
import com.intellij.util.indexing.FileBasedIndex;
import com.intellij.util.indexing.FileBasedIndexExtension;
import com.intellij.util.indexing.FileContent;
import com.intellij.util.indexing.ID;
import com.intellij.util.io.DataExternalizer;
import com.intellij.util.io.EnumeratorStringDescriptor;
import com.intellij.util.io.IOUtil;
import com.intellij.util.io.KeyDescriptor;
import com.intellij.util.text.StringTokenizer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

public final class JSPackageIndex extends FileBasedIndexExtension<String, List<JSPackageIndexInfo>> {
  private static final int myVersion = 12;

  public static final ID<String, List<JSPackageIndexInfo>> INDEX_ID = ID.create("js.package.index");
  private static final int KIND_MASK = 0xF;
  private static final int PUBLIC_MASK = 4;

  private final DataIndexer<String, List<JSPackageIndexInfo>, FileContent> myIndexer = new DataIndexer<>() {
    @Override
    public @NotNull Map<String, List<JSPackageIndexInfo>> map(final @NotNull FileContent inputData) {
      final Map<String, List<JSPackageIndexInfo>> map = new HashMap<>();

      StubTree tree = getStubTree(inputData);
      if (tree == null) return Collections.emptyMap();

      List<StubElement<?>> elementList = tree.getPlainList();
      int size = elementList.size();

      NextStub:
      for (int i = 0; i < size; ++i) {
        StubElement e = elementList.get(i);
        JSQualifiedStub element = null;
        boolean isPublic = false;
        if (e instanceof JSQualifiedStub) {
          element = (JSQualifiedStub)e;
        }
        if (e instanceof JSParameterStub ||
            e instanceof JSFunctionExpressionStub ||
            e instanceof JSDefinitionExpressionStub ||
            e instanceof JSPropertyStub) {
          element = null;
        }
        else if (e instanceof JSFunctionStub || e instanceof JSVariableStub) {
          StubElement parentStub = e.getParentStub();
          if (parentStub instanceof JSVarStatementStub) parentStub = parentStub.getParentStub();
          if (!(parentStub instanceof JSPackageStatementStub) && !(parentStub instanceof PsiFileStub)) element = null;
          if (i + 1 < size && elementList.get(i + 1) instanceof JSAttributeListStub) {
            isPublic = ((JSAttributeListStub)elementList.get(i + 1)).getExplicitAccessType() == JSAttributeList.AccessType.PUBLIC;
          }
        }
        else if (e instanceof JSClassStub) {
          if (i + 1 < size && elementList.get(i + 1) instanceof JSAttributeListStub) {
            isPublic = ((JSAttributeListStub)elementList.get(i + 1)).getExplicitAccessType() == JSAttributeList.AccessType.PUBLIC;
            i += 2;
            while (i < size) {
              StubElement<?> maybeAttrStub = elementList.get(i);
              if (maybeAttrStub instanceof JSAttributeNameValuePairStub) {
                i++;
              }
              else if (!(maybeAttrStub instanceof JSAttributeStub)) {
                --i;
                break;
              }
              else {
                if (JSResolveUtil.EXCLUDE_CLASS_METADATA.equals(((JSAttributeStub)maybeAttrStub).getName())) {
                  isPublic = false; // TODO
                }
                ++i;
              }
            }
          }

          StubElement parentStub = e.getParentStub();
          if (parentStub instanceof PsiFileStub) {
            if (element.getName() == null || (StringUtil.getPackageName(element.getQualifiedName()).isEmpty() && !isPublic)) {
              // TODO: remove once decompiler fixed to not produce qnames in as2 style
              continue NextStub;
            }
          }
        }

        if (element != null) indexQualifiedElement(element, map, isPublic);
      }

      return map;
    }

    private static void indexQualifiedElement(JSQualifiedStub element, Map<String, List<JSPackageIndexInfo>> map, boolean isPublic) {
      String qName = element.getQualifiedName();
      if (qName != null) {
        JSPackageIndexInfo.Kind kind =
          element instanceof JSClassStub ? ((JSClassStub<?>)element).isInterface() ? JSPackageIndexInfo.Kind.INTERFACE :
                                           JSPackageIndexInfo.Kind.CLASS :
          element instanceof JSFunctionStub ? JSPackageIndexInfo.Kind.FUNCTION :
          element instanceof JSVariableStub || element instanceof JSNamespaceDeclarationStub ? JSPackageIndexInfo.Kind.VARIABLE :
          JSPackageIndexInfo.Kind.PACKAGE;
        StringTokenizer tokenizer = new StringTokenizer(qName, ".");
        final StringBuilder builder = new StringBuilder(qName.length());
        String el = null;

        while (tokenizer.hasMoreElements()) {
          if (el != null) {
            if (!builder.isEmpty()) builder.append('.');
            builder.append(el);
          }

          el = tokenizer.nextElement();
          JSPackageIndexInfo.Kind currentKind = tokenizer.hasMoreElements() ? JSPackageIndexInfo.Kind.PACKAGE : kind;

          String key = !builder.isEmpty() ? builder.toString() : "";
          List<JSPackageIndexInfo> infoList = map.get(key);
          boolean toAdd = true;

          if (infoList == null) {
            map.put(key, infoList = new SmartList<>());
          }
          else {
            int size = infoList.size();
            for (int i = 0; i < size; ++i) {
              if (infoList.get(i).isEquivalentTo(el, currentKind, isPublic)) {
                toAdd = false;
                break;
              }
            }
          }

          if (toAdd) infoList.add(new JSPackageIndexInfo(el, currentKind, isPublic));
        }
      }
    }
  };

  public static @Nullable StubTree getStubTree(FileContent inputData) {
    final Stub rootStub = StubTreeBuilder.buildStubTree(inputData);
    if (!(rootStub instanceof PsiFileStub)) return null;
    return new StubTree((PsiFileStub)rootStub);
  }

  // getFileTypeByExtension is thread safe, do not introduce yet another lock
  private static final NullableLazyValue<FileType> ourSwfFileType = NullableLazyValue.lazyNullable(() -> {
    FileType result = FileTypeRegistry.getInstance().getFileTypeByExtension("swf");
    return result == UnknownFileType.INSTANCE ? null : result;
  });

  private final DataExternalizer<List<JSPackageIndexInfo>> myDataExternalizer = new DataExternalizer<>() {
    private final JSPackageIndexInfo.Kind[] kinds = JSPackageIndexInfo.Kind.values();

    @Override
    public void save(@NotNull DataOutput out, List<JSPackageIndexInfo> value) throws IOException {
      out.writeInt(value.size());
      for (JSPackageIndexInfo s : value) {
        out.writeByte((s.kind.ordinal() & KIND_MASK) | (s.isPublic ? 1 : 0) << PUBLIC_MASK);
        IOUtil.writeUTF(out, s.name);
      }
    }

    @Override
    public List<JSPackageIndexInfo> read(@NotNull DataInput in) throws IOException {
      int size = in.readInt();
      List<JSPackageIndexInfo> strings = new ArrayList<>(size);

      while (size-- > 0) {
        byte b = in.readByte();
        JSPackageIndexInfo.Kind kind = kinds[b & KIND_MASK];
        String s = IOUtil.readUTF(in);
        strings.add(new JSPackageIndexInfo(s, kind, (b >>> PUBLIC_MASK) == 1));
      }
      return strings;
    }
  };

  @Override
  public @NotNull ID<String, List<JSPackageIndexInfo>> getName() {
    return INDEX_ID;
  }

  @Override
  public @NotNull Collection<FileType> getFileTypesWithSizeLimitNotApplicable() {
    return ContainerUtil.createMaybeSingletonList(ourSwfFileType.getValue());
  }

  @Override
  public @NotNull DataIndexer<String, List<JSPackageIndexInfo>, FileContent> getIndexer() {
    return myIndexer;
  }

  @Override
  public @NotNull KeyDescriptor<String> getKeyDescriptor() {
    return EnumeratorStringDescriptor.INSTANCE;
  }

  @Override
  public @NotNull DataExternalizer<List<JSPackageIndexInfo>> getValueExternalizer() {
    return myDataExternalizer;
  }

  @Override
  public @NotNull FileBasedIndex.InputFilter getInputFilter() {
    return new DefaultFileTypeSpecificInputFilter(ActionScriptFileType.INSTANCE, ourSwfFileType.getValue()) {
      @Override
      public boolean acceptInput(final @NotNull VirtualFile file) {
        FileType fileType = ourSwfFileType.getValue();
        return fileType  == null || !FileTypeRegistry.getInstance().isFileOfType(file, fileType) || file.getFileSystem().getProtocol().equals(StandardFileSystems.JAR_PROTOCOL);
      }
    };
  }

  @Override
  public boolean dependsOnFileContent() {
    return true;
  }

  @Override
  public int getVersion() {
    return myVersion;
  }

  public static boolean processElementsInScope(final @NotNull String packageName,
                                               final @Nullable String targetName,
                                               final PackageElementsProcessor processor,
                                               final GlobalSearchScope searchScope,
                                               Project project) {
    Map<VirtualFile, List<JSPackageIndexInfo>> indexValues = new HashMap<>();
    FileBasedIndex.ValueProcessor<List<JSPackageIndexInfo>> indexProcessor = (file, members) -> {
      indexValues.put(file, members);

      return true;
    };

    if (targetName == null) {
      FileBasedIndex.getInstance().processValues(INDEX_ID, packageName, null, indexProcessor, searchScope);
    }
    else {
      String target = ActionScriptResolveUtil.buildQualifiedName(packageName, targetName);
      FileBasedIndex.getInstance().processValues(INDEX_ID, target, null, indexProcessor, searchScope);
    }

    for (Map.Entry<VirtualFile, List<JSPackageIndexInfo>> entry : indexValues.entrySet()) {
      VirtualFile file = entry.getKey();
      if (targetName != null && !processor.process(file, targetName, JSPackageIndexInfo.Kind.PACKAGE, true)) {
        return false;
      }

      for (JSPackageIndexInfo className : entry.getValue()) {
        if (!processor.process(file, className.name, className.kind, className.isPublic)) {
          return false;
        }
      }
    }

    Processor<VirtualFile> vfileProcessor = virtualFile -> {
      JSPackageIndexInfo.Kind kind = null;
      if (virtualFile.isDirectory()) {
        if (StringUtil.isJavaIdentifier(virtualFile.getName())) {
          kind = JSPackageIndexInfo.Kind.PACKAGE;
        }
      }
      else if (FlexSupportLoader.isMxmlOrFxgFile(virtualFile)) {
        kind = JSPackageIndexInfo.Kind.CLASS;
      }
      if (kind == null) {
        return true;
      }
      return processor.process(virtualFile, virtualFile.getNameWithoutExtension(), kind, true);
    };
    for (JSResolveHelper helper : JSResolveHelper.EP_NAME.getExtensionList()) {
      if (!helper.processPackage(packageName, targetName, vfileProcessor, searchScope, project)) {
        return false;
      }
    }
    return true;
  }

  public interface PackageQualifiedElementsProcessor {
    boolean process(String qualifiedName, JSPackageIndexInfo.Kind kind, boolean isPublic);
  }

  public static boolean processElementsInScopeRecursive(@NotNull String packageName,
                                                        PackageQualifiedElementsProcessor processor,
                                                        GlobalSearchScope searchScope,
                                                        Project project) {
    final Collection<String> packagesToProcess = new HashSet<>();
    packagesToProcess.add(packageName);
    while (!packagesToProcess.isEmpty()) {
      final String currentPackage = ContainerUtil.getFirstItem(packagesToProcess, null);
      if (!processElementsInScope(currentPackage, null, new PackageElementsProcessor() {
        @Override
        public boolean process(VirtualFile file, @NotNull String name, JSPackageIndexInfo.Kind kind, boolean isPublic) {
          final String qualifiedName = ActionScriptResolveUtil.buildQualifiedName(currentPackage, name);
          if (!processor.process(qualifiedName, kind, isPublic)) {
            return false;
          }
          if (kind == JSPackageIndexInfo.Kind.PACKAGE) {
            packagesToProcess.add(qualifiedName);
          }
          return true;
        }
      }, searchScope, project)) {
        return false;
      }
      packagesToProcess.remove(currentPackage);
    }
    return true;
  }
}
