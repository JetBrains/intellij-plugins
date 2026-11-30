package org.jetbrains.idea.perforce.perforce.connections;

import com.intellij.openapi.Disposable;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Pair;
import com.intellij.openapi.util.io.FileUtil;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.openapi.vfs.VirtualFileEvent;
import com.intellij.openapi.vfs.VirtualFileListener;
import com.intellij.openapi.vfs.VirtualFileMoveEvent;
import com.intellij.openapi.vfs.VirtualFilePropertyEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.VisibleForTesting;
import org.jetbrains.idea.perforce.application.PerforceVcs;
import org.jetbrains.idea.perforce.perforce.PerforceSettings;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Objects;

/**
 * Listen P4 config files changes located in the project content roots and thus available in VFS.
 * <p/>
 * For listening config file changes located outside project roots consider to use {@link PerforceExternalConfigTracker}
 */
public class PerforceP4ConfigVirtualFileListener implements VirtualFileListener {
  private final PerforceConnectionManagerI myConnectionManager;
  private final Project myProject;
  private static final Logger LOG = Logger.getInstance(PerforceP4ConfigVirtualFileListener.class);
  /** What p4 reads when P4IGNORE is not set. */
  private static final String DEFAULT_IGNORE_FILES = ".p4ignore;p4ignore.txt";
  private final P4EnvHelper myP4EnvHelper;

  public PerforceP4ConfigVirtualFileListener(@NotNull PerforceConnectionManagerI connectionManager,
                                             @NotNull Project project,
                                             @NotNull Disposable parentDisposable) {
    myConnectionManager = connectionManager;
    myProject = project;
    myP4EnvHelper = P4EnvHelper.getConfigHelper(myProject);
    project.getMessageBus().connect(parentDisposable).subscribe(P4ConfigListener.TOPIC, new MyPerforceConfigListener());
  }

  @Override
  public void propertyChanged(@NotNull VirtualFilePropertyEvent event) {
    processFileEvent(event);
  }

  @Override
  public void contentsChanged(@NotNull VirtualFileEvent event) {
    processFileEvent(event);
  }

  @Override
  public void fileCreated(@NotNull VirtualFileEvent event) {
    processFileEvent(event);
  }

  @Override
  public void fileDeleted(@NotNull VirtualFileEvent event) {
    processFileEvent(event);
  }

  @Override
  public void fileMoved(@NotNull VirtualFileMoveEvent event) {
    processFileEvent(event);
  }

  @Override
  public void beforePropertyChange(@NotNull VirtualFilePropertyEvent event) {
    processFileEvent(event);
  }

  @Override
  public void beforeContentsChange(@NotNull VirtualFileEvent event) {
    processFileEvent(event);
  }

  @Override
  public void beforeFileDeletion(@NotNull VirtualFileEvent event) {
    processFileEvent(event);
  }

  @Override
  public void beforeFileMovement(@NotNull VirtualFileMoveEvent event) {
    processFileEvent(event);
  }

  private boolean isConfigFileName(@NotNull String fileName) {
    PerforceMultipleConnections multipleConnections = myConnectionManager.getMultipleConnectionObject();
    if (multipleConnections != null) {
      for (Pair<VirtualFile, P4ConnectionParameters> parameters : multipleConnections.getAllConnectionParameters()) {
        if (Objects.equals(parameters.second.getConfigFileName(), fileName)) {
          return true;
        }
      }
    }

    return false;
  }

  private boolean isIgnoreFile(@NotNull String fileName, @NotNull String filePath) {
    String p4Ignore = myP4EnvHelper.getP4Ignore();
    if (matchesIgnoreSetting(p4Ignore != null ? p4Ignore : DEFAULT_IGNORE_FILES, fileName, filePath)) {
      return true;
    }

    if (matchesIgnoreSetting(PerforceSettings.getSettings(myProject).getPathToIgnore(), fileName, filePath)) {
      return true;
    }

    PerforceMultipleConnections multipleConnections = myConnectionManager.getMultipleConnectionObject();
    if (multipleConnections != null) {
      for (Pair<VirtualFile, P4ConnectionParameters> parameters : multipleConnections.getAllConnectionParameters()) {
        if (matchesIgnoreSetting(parameters.second.getIgnoreFileName(), fileName, filePath)) {
          return true;
        }
      }
    }

    return false;
  }

  /** Matches a changed path against the semicolon-separated entries in P4IGNORE. */
  @VisibleForTesting
  static boolean matchesIgnoreSetting(@Nullable String setting, @NotNull String fileName, @NotNull String filePath) {
    if (setting == null) return false;
    for (String entry : StringUtil.tokenize(setting, ";")) {
      String rule = FileUtil.toSystemIndependentName(entry);
      if (rule.indexOf('/') >= 0) rule = normalizeRulePath(rule);
      if (rule.isEmpty()) continue;
      if (FileUtil.isAbsolute(rule)) {
        if (FileUtil.pathsEqual(rule, filePath)) return true;
      }
      else {
        String relative = rule;
        while (relative.startsWith("../")) relative = relative.substring(3);
        if (relative.isEmpty()) continue;
        if (relative.indexOf('/') < 0) {
          if (FileUtil.pathsEqual(relative, fileName)) return true;
        }
        else if (filePath.length() > relative.length() &&
                 filePath.charAt(filePath.length() - relative.length() - 1) == '/' &&
                 FileUtil.pathsEqual(filePath.substring(filePath.length() - relative.length()), relative)) {
          return true;
        }
      }
    }
    return false;
  }

  private static @NotNull String normalizeRulePath(@NotNull String rule) {
    try {
      return FileUtil.toSystemIndependentName(Paths.get(rule).normalize().toString());
    }
    catch (InvalidPathException e) {
      return rule;
    }
  }

  private void processFileEvent(final VirtualFileEvent event) {
    processFileChanged(event.getFileName(), event.getFile().getPath());
  }

  private void processFileChanged(@NotNull String fileName, @NotNull String filePath) {
    if (isIgnoreFile(fileName, filePath)) {
      LOG.debug("p4ignore file changed");
      PerforceVcs.getInstance(myProject).getOnlineChangeProvider().discardCache();
    }

    if (isConfigFileName(fileName)) {
      LOG.debug("p4config file changed");
      myConnectionManager.updateConnections();
    }
  }

   private class MyPerforceConfigListener implements P4ConfigListener {

     @Override
     public void notifyConfigChanged(@NotNull String configPath) {
       try {
         Path path = Paths.get(configPath);
         Path fileNamePath = path.getFileName();

         if (fileNamePath != null) {
           processFileChanged(fileNamePath.toString(), FileUtil.toSystemIndependentName(configPath));
         }
         else {
           LOG.warn("Invalid config path: " + configPath);
         }
       }
       catch (InvalidPathException e) {
         LOG.warn("Invalid config path: " + configPath, e);
       }
     }
   }
}
