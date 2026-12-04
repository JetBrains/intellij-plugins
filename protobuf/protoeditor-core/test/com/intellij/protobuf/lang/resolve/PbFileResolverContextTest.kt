package com.intellij.protobuf.lang.resolve

import com.intellij.openapi.Disposable
import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.openapi.extensions.LoadingOrder
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightModuleFixture
import com.intellij.protobuf.ide.settings.PbProjectSettings
import com.intellij.protobuf.lang.resolve.FileResolveProvider.ChildEntry
import com.intellij.psi.PsiElement
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.TestDisposable
import com.intellij.testFramework.junit5.fixture.projectFixture
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@TestApplication
class PbFileResolverContextTest {
  companion object {
    private val projectFixture = projectFixture(openAfterCreation = true)
  }

  private val myFixture by codeInsightModuleFixture(projectFixture)

  private lateinit var disposable: Disposable

  @BeforeEach
  fun beforeEachTest(@TestDisposable disposable: Disposable) {
    this.disposable = disposable
    PbProjectSettings.getInstance(myFixture.project).apply {
      isIncludeContentRoots = false
      isIncludeProtoDirectories = false
      isThirdPartyConfigurationEnabled = false
      isIndexBasedResolveEnabled = false
      importPathEntries = mutableListOf()
    }
  }

  @Test
  fun `test a provider gets the importing element and chooses the file by it`() {
    val v1 = protoFile("v1/api.proto")
    val v2 = protoFile("v2/api.proto")
    val app1 = myFixture.addFileToProject("app1.proto", "syntax = \"proto3\";")
    val app2 = myFixture.addFileToProject("app2.proto", "syntax = \"proto3\";")
    registerProvider(object : TestProvider() {
      override fun findFile(path: String, context: PsiElement): VirtualFile? =
        if (context.containingFile.name == "app1.proto") v1 else v2
    })

    assertEquals(listOf(v1), findFiles("api.proto", app1))
    assertEquals(listOf(v2), findFiles("api.proto", app2))
  }

  @Test
  fun `test provider gets importing element and chooses child entries by it`() {
    val app1 = myFixture.addFileToProject("app1.proto", "syntax = \"proto3\";")
    val app2 = myFixture.addFileToProject("app2.proto", "syntax = \"proto3\";")
    registerProvider(object : TestProvider() {
      override fun getChildEntries(path: String, context: PsiElement): Collection<ChildEntry> =
        listOf(ChildEntry.directory(if (context.containingFile.name == "app1.proto") "v1" else "v2"))
    })

    val v1 = ChildEntry.directory("v1")
    val v2 = ChildEntry.directory("v2")
    assertEquals(listOf(true, false), childEntries("", app1).let { listOf(v1 in it, v2 in it) })
    assertEquals(listOf(false, true), childEntries("", app2).let { listOf(v1 in it, v2 in it) })
  }

  @Test
  fun `test provider that owns importing element hides files and child entries of other providers`() {
    val owned = myFixture.addFileToProject("owned.proto", "syntax = \"proto3\";")
    val free = myFixture.addFileToProject("free.proto", "syntax = \"proto3\";")
    val otherFile = protoFile("other/api.proto")
    registerProvider(object : TestProvider() {
      override fun findFile(path: String, context: PsiElement): VirtualFile? = null

      override fun getChildEntries(path: String, context: PsiElement): Collection<ChildEntry> = listOf(ChildEntry.directory("owner"))

      override fun ownsContext(context: PsiElement): Boolean = context.containingFile.name == "owned.proto"
    })
    registerProvider(object : TestProvider() {
      override fun findFile(path: String, context: PsiElement): VirtualFile = otherFile

      override fun getChildEntries(path: String, context: PsiElement): Collection<ChildEntry> = listOf(ChildEntry.directory("other"))
    })

    assertEquals(emptyList<VirtualFile>(), findFiles("api.proto", owned))
    assertEquals(listOf(otherFile), findFiles("api.proto", free))
    assertEquals(listOf(ChildEntry.directory("owner")), childEntries("", owned))
    assertEquals(true, childEntries("", free).containsAll(listOf(ChildEntry.directory("owner"), ChildEntry.directory("other"))))
  }

  private fun protoFile(path: String): VirtualFile =
    myFixture.addFileToProject(path, "syntax = \"proto3\";").virtualFile

  private fun findFiles(path: String, context: PsiElement): List<VirtualFile> = runReadActionBlocking {
    PbFileResolver.findFilesForContext(path, context).map { it.virtualFile }
  }

  private fun childEntries(path: String, context: PsiElement): List<ChildEntry> = runReadActionBlocking {
    PbFileResolver.getChildNamesForContext(path, context).toList()
  }

  private fun registerProvider(provider: FileResolveProvider) {
    myFixture.project.extensionArea
      .getExtensionPoint(FileResolveProvider.EP_NAME)
      .registerExtension(provider, LoadingOrder.LAST, disposable)
  }

  private abstract class TestProvider : FileResolveProvider {
    override fun findFile(path: String, project: Project): VirtualFile? = null

    override fun getChildEntries(path: String, project: Project): Collection<ChildEntry> = emptyList()

    override fun getDescriptorFile(project: Project): VirtualFile? = null

    override fun getSearchScope(project: Project): GlobalSearchScope = GlobalSearchScope.EMPTY_SCOPE
  }
}
