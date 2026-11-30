package org.jetbrains.idea.perforce

import com.intellij.openapi.project.Project
import com.intellij.openapi.util.registry.Registry
import com.intellij.openapi.vcs.FilePath
import com.intellij.openapi.vcs.FileStatus
import com.intellij.openapi.vcs.FileStatusManager
import com.intellij.openapi.vcs.VcsConfiguration
import com.intellij.openapi.vcs.VcsShowConfirmationOption
import com.intellij.openapi.vcs.changes.IgnoredFileDescriptor
import com.intellij.openapi.vcs.changes.IgnoredFileProvider
import com.intellij.openapi.vcs.changes.VcsDirtyScopeManager
import com.intellij.openapi.vcs.changes.unversionedFiles
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.testFramework.UsefulTestCase.assertNull
import com.intellij.testFramework.UsefulTestCase.assertOneElement
import com.intellij.testFramework.UsefulTestCase.assertSameElements
import com.intellij.testFramework.UsefulTestCase.assertTrue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import org.jetbrains.idea.perforce.application.PerforceIgnoredDirectoryProvider
import org.jetbrains.idea.perforce.application.PerforceRepositoryLocation
import org.jetbrains.idea.perforce.application.PerforceVcs
import org.jetbrains.idea.perforce.perforce.connections.AbstractP4Connection
import org.jetbrains.idea.perforce.perforce.connections.P4ConfigFields
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

abstract class PerforceIgnoredTest : PerforceTestCase() {

  var myCommands: MutableList<String>? = null

  @Before
  override fun before() {
    super.before()
    myCommands = AbstractP4Connection.dumpCommands(myTestRootDisposable)
  }

  @After
  override fun after() {
    myCommands = null
    super.after()
  }

  @Test
  fun testIgnoredFiles() {
    setStandardConfirmation("Perforce", VcsConfiguration.StandardConfirmation.ADD, VcsShowConfirmationOption.Value.DO_NOTHING_SILENTLY)

    ignoreFiles(System.lineSeparator() + "a.txt")
    val a = createFileInCommand("a.txt", "")
    val b = createFileInCommand("b.txt", "")
    refreshChanges()

    assertSameElements(changeListManager.unversionedFiles, b)
    assertEquals(FileStatus.IGNORED, FileStatusManager.getInstance(myProject).getStatus(a))
  }

  @Test
  fun `files with ellipsis in name`() {
    setStandardConfirmation("Perforce", VcsConfiguration.StandardConfirmation.ADD, VcsShowConfirmationOption.Value.DO_NOTHING_SILENTLY)

    val file = createFileInCommand("some...file.txt", "content")
    refreshChanges()

    assertTrue(changeListManager.allChanges.isEmpty())
    assertTrue(changeListManager.unversionedFiles.toSet() == setOf(file))
    assertTrue(changeListManager.modifiedWithoutEditing.isEmpty())
  }

  @Test
  fun `automatic force refresh after p4ignore file changes`() {
    val customName = "customName"

    val env = HashMap<String, String>()
    env[P4ConfigFields.P4IGNORE.name] = customName
    AbstractP4Connection.setTestEnvironment(env, myTestRootDisposable)

    setStandardConfirmation("Perforce", VcsConfiguration.StandardConfirmation.ADD, VcsShowConfirmationOption.Value.DO_NOTHING_SILENTLY)
    val p4config = createFileInCommand(TEST_P4CONFIG, createP4Config("test"))
    val p4ignore = createFileInCommand(customName, P4_IGNORE_NAME + System.lineSeparator() + customName + System.lineSeparator() + "a.txt")
    val a = createFileInCommand("a.txt", "")
    val b = createFileInCommand("b.txt", "")
    refreshChanges()

    assertSameElements(changeListManager.unversionedFiles, b, p4config)
    assertEquals(FileStatus.IGNORED, FileStatusManager.getInstance(myProject).getStatus(a))

    editFileInCommand(p4ignore, P4_IGNORE_NAME)
    discardUnversionedCache()
    changeListManager.waitUntilRefreshed()
    assertSameElements(changeListManager.unversionedFiles, a, b, p4ignore, p4config)
  }

  @Test
  fun `refresh skips provider checks for known Perforce ignores`() {
    assertEquals(0, countIgnoreChecksForKnownPerforceIgnores())
  }

  @Test
  fun `refresh checks known Perforce ignores when the shortcut is disabled`() {
    Registry.get("p4.skip.known.ignored.local.files").setValue(false, myTestRootDisposable)
    assertTrue(countIgnoreChecksForKnownPerforceIgnores() > 0)
  }

  private fun countIgnoreChecksForKnownPerforceIgnores(): Int {
    noConfirmations()
    ignoreFiles(System.lineSeparator() + "*.obj")
    val ignored = createFileInCommand("Output.obj", "")
    val unversioned = createFileInCommand("New.cpp", "")
    refreshChanges()
    assertEquals(FileStatus.IGNORED, FileStatusManager.getInstance(myProject).getStatus(ignored))

    val checks = AtomicInteger()
    registerProvider {
      if (it.name == ignored.name) checks.incrementAndGet()
      false
    }
    plainRefresh()
    assertTrue(unversioned in changeListManager.unversionedFiles)
    assertTrue(changeListManager.modifiedWithoutEditing.isEmpty())
    return checks.get()
  }

  @Test
  fun `refresh checks each directory once for recursive providers`() {
    noConfirmations()
    val directory = createDirInCommand(myWorkingCopyDir, "Intermediate")
    repeat(3) { createFileInCommand(directory, "Output$it.obj", "") }
    val canReuseDirectoryVerdicts = AtomicBoolean(true)
    val directoryChecks = AtomicInteger()
    val fileChecks = AtomicInteger()
    registerProvider(reuseDirectories = canReuseDirectoryVerdicts::get) {
      if ("Intermediate" !in it.path.split('/')) return@registerProvider false
      if (it.isDirectory) directoryChecks.incrementAndGet() else fileChecks.incrementAndGet()
      true
    }
    refreshChanges()
    directoryChecks.set(0)
    fileChecks.set(0)

    plainRefresh()
    assertEquals(1, directoryChecks.get())
    assertEquals(0, fileChecks.get())

    canReuseDirectoryVerdicts.set(false)
    directoryChecks.set(0)
    plainRefresh()
    assertEquals(0, directoryChecks.get())
    assertTrue(fileChecks.get() > 0)

    canReuseDirectoryVerdicts.set(true)
    fileChecks.set(0)
    Registry.get("p4.skip.provider.ignored.directories").setValue(false, myTestRootDisposable)
    plainRefresh()
    assertTrue(fileChecks.get() > 0)
  }

  @Test
  fun `refresh checks a tracked file when its provider ignores only the directory`() {
    val dir = createDirInCommand(myWorkingCopyDir, "Intermediate")
    val tracked = createAndSubmit(dir, "Tracked.cpp")
    registerProvider { it.isDirectory && it.name == dir.name }

    editExternally(tracked, "hijacked")
    plainRefresh()
    assertSameElements(changeListManager.modifiedWithoutEditing, tracked)
  }

  @Test
  fun `refresh reports a tracked file made writable while ignored`() {
    val ignoring = AtomicBoolean(true)
    val tracked = createAndSubmit(myWorkingCopyDir, "Tracked.cpp")
    registerProvider { ignoring.get() && it.name == tracked.name }

    editExternally(tracked, "hijacked")
    plainRefresh()
    assertTrue(changeListManager.modifiedWithoutEditing.isEmpty())

    ignoring.set(false)
    plainRefresh()
    assertSameElements(changeListManager.modifiedWithoutEditing, tracked)
  }

  private fun createAndSubmit(dir: VirtualFile, name: String): VirtualFile {
    noConfirmations()
    val file = createFileInCommand(dir, name, "content")
    addFile(VfsUtilCore.getRelativePath(file, myWorkingCopyDir)!!)
    submitDefaultList("initial")
    file.refresh(false, false)
    refreshChanges()
    assertFalse(file.isWritable)
    return file
  }

  private fun noConfirmations() {
    setStandardConfirmation("Perforce", VcsConfiguration.StandardConfirmation.ADD, VcsShowConfirmationOption.Value.DO_NOTHING_SILENTLY)
    setStandardConfirmation("Perforce", VcsConfiguration.StandardConfirmation.REMOVE, VcsShowConfirmationOption.Value.DO_NOTHING_SILENTLY)
  }

  private fun registerProvider(reuseDirectories: (() -> Boolean)? = null, isIgnored: (FilePath) -> Boolean) {
    val provider = object : IgnoredFileProvider {
      override fun isIgnoredFile(project: Project, filePath: FilePath): Boolean = isIgnored(filePath)
      override fun getIgnoredFiles(project: Project): Set<IgnoredFileDescriptor> = emptySet()
      override fun getIgnoredGroupDescription(): String = "test"
    }
    IgnoredFileProvider.IGNORE_FILE.point.registerExtension(provider, myTestRootDisposable)
    if (reuseDirectories != null) {
      val directoryProvider = object : PerforceIgnoredDirectoryProvider {
        override fun isApplicable(project: Project): Boolean = reuseDirectories()
        override fun isIgnoredDirectory(project: Project, directory: FilePath): Boolean = isIgnored(directory)
      }
      PerforceIgnoredDirectoryProvider.EP_NAME.point.registerExtension(directoryProvider, myTestRootDisposable)
    }
  }

  private fun plainRefresh() {
    VcsDirtyScopeManager.getInstance(myProject).markEverythingDirty()
    changeListManager.ensureUpToDate()
  }

  @Test
  fun `test no incoming changes from ignored directory`() {
    assumeTrue(Registry.`is`("p4.use.p4.sync.for.incoming.files"))
    setStandardConfirmation("Perforce", VcsConfiguration.StandardConfirmation.ADD, VcsShowConfirmationOption.Value.DO_NOTHING_SILENTLY)

    val idea = createDirInCommand(myWorkingCopyDir, ".idea")
    createFileInCommand("a.txt", "")
    addFile("a.txt")
    verify(runP4WithClient("sync", "//depot/...@0"))

    ignoreFiles(System.lineSeparator() + ".idea")
    submitDefaultList("initial")
    verify(runP4WithClient("sync", "//depot/...@0"))

    val provider = PerforceVcs.getInstance(myProject).committedChangesProvider
    assertOneElement(provider.getIncomingFiles(PerforceRepositoryLocation.create(myWorkingCopyDir, myProject))!!)
    assertTrue(provider.getIncomingFiles(PerforceRepositoryLocation.create(idea, myProject))!!.isEmpty())
  }

}

class WithoutIgnoresCommandTest : PerforceIgnoredTest()

class WithIgnoresCommandTest : PerforceIgnoredTest() {

  override fun getPerforceVersion(): String {
    return "2016.2"
  }

  @After
  override fun after() {
    try {
      assertNull(myCommands!!.find { it.contains("add -f") })
      assertNull(myCommands!!.find { it.contains("add -n") })
    }
    finally {
      super.after()
    }
  }
}
