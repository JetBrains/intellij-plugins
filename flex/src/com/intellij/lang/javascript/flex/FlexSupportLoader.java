package com.intellij.lang.javascript.flex;

import com.intellij.lang.javascript.JSLanguageDialect;
import com.intellij.lang.javascript.dialects.ECMAL4LanguageDialect;
import com.intellij.openapi.fileTypes.FileType;
import com.intellij.openapi.fileTypes.FileTypeRegistry;
import com.intellij.openapi.fileTypes.UnknownFileType;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiFile;
import com.intellij.util.ArrayUtil;
import org.jetbrains.annotations.NonNls;
import org.jetbrains.annotations.NotNull;

public final class FlexSupportLoader {
  public static final JSLanguageDialect ECMA_SCRIPT_L4 = ECMAL4LanguageDialect.getInstance();

  public static final @NonNls String ECMA_SCRIPT_L4_FILE_EXTENSION = "as";
  public static final @NonNls String ECMA_SCRIPT_L4_FILE_EXTENSION2 = "js2";
  public static final @NonNls String ECMA_SCRIPT_L4_FILE_EXTENSION3 = "es";

  public static final @NonNls String FXG_FILE_EXTENSION = "fxg";
  public static final @NonNls String FXG_FILE_EXTENSION_DOT = "." + FXG_FILE_EXTENSION;

  public static final @NonNls String MXML_FILE_EXTENSION = "mxml";
  public static final @NonNls String MXML_FILE_EXTENSION_DOT = "." + MXML_FILE_EXTENSION;

  public static final @NonNls String MXML_URI = "http://www.adobe.com/2006/mxml";
  public static final @NonNls String MXML_URI3 = "http://ns.adobe.com/mxml/2009";

  public static final @NonNls String[] LANGUAGE_NAMESPACES = {MXML_URI, MXML_URI3};

  public static FileType getMxmlFileType() {
    return MxmlFileTypeHolder.mxmlFileType;
  }

  public static boolean isFlexMxmFile(final @NotNull PsiFile file) {
    return isFlexMxmFile(file.getViewProvider().getVirtualFile());
  }

  public static boolean isFlexMxmFile(final @NotNull VirtualFile file) {
    return isMxmlFileType(file) && nameHasMxmlExtension(file.getName());
  }

  public static boolean isMxmlOrFxgFile(final @NotNull PsiFile file) {
    return isMxmlOrFxgFile(file.getViewProvider().getVirtualFile());
  }

  public static boolean isMxmlOrFxgFile(final @NotNull VirtualFile file) {
    return isMxmlFileType(file)
           && (nameHasMxmlExtension(file.getName()) || StringUtil.toLowerCase(file.getName()).endsWith(FXG_FILE_EXTENSION_DOT));
  }

  public static boolean isFxgFile(final @NotNull VirtualFile file) {
    return isMxmlFileType(file)
           && StringUtil.toLowerCase(file.getName()).endsWith(FXG_FILE_EXTENSION_DOT);
  }

  private static boolean isMxmlFileType(@NotNull VirtualFile file) {
    FileType mxmlFileType = MxmlFileTypeHolder.mxmlFileType;
    return mxmlFileType != null && FileTypeRegistry.getInstance().isFileOfType(file, mxmlFileType);
  }

  private static boolean nameHasMxmlExtension(final @NotNull String fileName) {
    final String lowercaseName = StringUtil.toLowerCase(fileName);
    return lowercaseName.endsWith(MXML_FILE_EXTENSION_DOT);
  }

  public static boolean isFlexMxmFile(@NotNull String filename) {
    FileType fileType = MxmlFileTypeHolder.mxmlFileType;
    return fileType != null && FileTypeRegistry.getInstance().getFileTypeByFileName(filename) == fileType && nameHasMxmlExtension(filename);
  }

  public static boolean isLanguageNamespace(final String namespace) {
    return ArrayUtil.contains(namespace, LANGUAGE_NAMESPACES);
  }

  static final class MxmlFileTypeHolder {
    private static final FileType mxmlFileType;

    static {
      FileType mxmlFileTypeL = FileTypeRegistry.getInstance().getFileTypeByExtension("mxml");
      if (mxmlFileTypeL == UnknownFileType.INSTANCE) mxmlFileTypeL = null;
      mxmlFileType = mxmlFileTypeL;
    }
  }
}
