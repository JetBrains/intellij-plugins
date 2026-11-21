// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2

import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.javascript.testFramework.web.WebFrameworkTestCase
import com.intellij.lang.javascript.waitEmptyServiceQueueForService
import com.intellij.lang.typescript.compiler.TypeScriptService
import com.intellij.lang.typescript.compiler.languageService.TypeScriptServerServiceImpl
import com.intellij.lang.typescript.lsp.TypeScriptGoLspClientDescriptor
import com.intellij.lang.typescript.lsp.TypeScriptGoLspIntegrationProvider
import com.intellij.lang.typescript.service.TypeScriptServiceFixture
import com.intellij.lang.typescript.service.TypeScriptServiceInstaller
import com.intellij.lang.typescript.tsc.TypeScriptServiceTestMixin
import com.intellij.lang.typescript.tsc.servicePredicateForTsGo
import com.intellij.lang.typescript.tsc.servicePredicateForTsKotlinLs
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.registry.Registry
import com.intellij.platform.lsp.api.LspClientDescriptor
import com.intellij.platform.lsp.api.LspClientManager
import com.intellij.platform.lsp.api.LspIntegrationProvider
import com.intellij.platform.lsp.impl.LspClientImpl
import com.intellij.platform.lsp.impl.LspClientManagerImpl
import com.intellij.polySymbols.testFramework.HybridTestMode
import com.intellij.testFramework.PlatformTestUtil.dispatchAllEventsInIdeEventQueue
import com.intellij.testFramework.replaceService
import com.intellij.testFramework.runInEdtAndWait
import com.intellij.util.application
import org.angular2.codeInsight.refactoring.Angular2CliComponentGeneratorMockImpl
import org.angular2.lang.expr.service.Angular2TypeScriptService
import org.angular2.options.AngularServiceSettings
import org.angular2.options.configureAngularSettingsService
import org.angular2.refactoring.extractComponent.Angular2CliComponentGenerator
import org.junit.Assume
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.io.File
import kotlin.reflect.KClass

@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.CLASS)
annotation class TestNoService

@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.CLASS)
annotation class TestTsNode

@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.CLASS)
annotation class TestTsKotlin

/**
 * Runs the class also in [Angular2TestCase.TypeScriptServiceKind.TsKotlin5]:
 * the TSNode server of TypeScript 5.9.3 with the TSKotlin engine `tskotlin5` for the types.
 * The kind reads a file with the infix `.tskotlin5` first, then the default (TSNode) file.
 * `## Differences in the IDE tests` of `plugins/JavaScriptLanguage/tskotlin5/README.md` lists the results that differ.
 */
@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.CLASS)
annotation class TestTsKotlin5

@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.CLASS)
annotation class TestTsKotlinLs

/**
 * Runs the class also in [Angular2TestCase.TypeScriptServiceKind.TsKotlin5Ls]:
 * the TSKotlin language service on the TSKotlin engine `tskotlin5`.
 * The kind reads a file with the infix `.tskotlin5ls` first, then the `.tskotlin5` file, then the default file.
 * `## Differences of the language service mode` of `plugins/JavaScriptLanguage/tskotlin5/README.md` lists the results that differ.
 */
@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.CLASS)
annotation class TestTsKotlin5Ls

@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.CLASS)
annotation class TestTsGoProxy

@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.FUNCTION)
annotation class SkipNoService

@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.FUNCTION)
annotation class SkipTsNode

@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.FUNCTION)
annotation class SkipTsKotlin

@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.FUNCTION)
annotation class SkipTsKotlinLs

@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.FUNCTION)
annotation class SkipTsKotlin5

@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.FUNCTION)
annotation class SkipTsKotlin5Ls

@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.FUNCTION)
annotation class SkipTsGoProxy

@RunWith(com.intellij.testFramework.Parameterized::class)
abstract class Angular2TestCase(
  override val testCasePath: String,
) : WebFrameworkTestCase() {

  enum class TypeScriptServiceKind(val annotationClass: KClass<out Annotation>, val skipTestAnnotationClass: KClass<out Annotation>) {
    None(TestNoService::class, SkipNoService::class),
    TsNode(TestTsNode::class, SkipTsNode::class),
    TsKotlin(TestTsKotlin::class, SkipTsKotlin::class),
    TsKotlinLs(TestTsKotlinLs::class, SkipTsKotlinLs::class),

    /**
     * The TSNode server of TypeScript 5.9.3 with the Angular plugin runs, and the TSKotlin engine `tskotlin5` gives the types.
     * The kind reads a file with the `.tskotlin5` infix, and then the default (TSNode) file. It never reads a `.tsgo` file.
     *
     * The default files hold the results of the bundled TypeScript 6.0.3.
     * A `.tskotlin5` file holds a result of the TypeScript 5.9.3 era from before commit `1bf19e9f2ed4e`,
     * or the actual result of the 5.x engine when it differs from TSNode.
     */
    TsKotlin5(TestTsKotlin5::class, SkipTsKotlin5::class),

    /**
     * The TSKotlin language service runs on the TSKotlin engine `tskotlin5`. No TSNode server runs.
     * The kind reads a file with the `.tskotlin5ls` infix, then the `.tskotlin5` file, and then the default file.
     * It never reads a `.tsgo` file.
     */
    TsKotlin5Ls(TestTsKotlin5Ls::class, SkipTsKotlin5Ls::class),
    TsGoProxy(TestTsGoProxy::class, SkipTsGoProxy::class),
  }

  @Parameterized.Parameter
  @JvmField
  var serviceKind: TypeScriptServiceKind = TypeScriptServiceKind.None

  private val serverPredicate: (TypeScriptService) -> Boolean by lazy(LazyThreadSafetyMode.PUBLICATION) {
    when (serviceKind) {
      TypeScriptServiceKind.None,
      TypeScriptServiceKind.TsNode,
      TypeScriptServiceKind.TsKotlin5 -> { service: TypeScriptService ->
        service is Angular2TypeScriptService
      }
      TypeScriptServiceKind.TsKotlin -> servicePredicateForTsGo
      TypeScriptServiceKind.TsKotlinLs,
      TypeScriptServiceKind.TsKotlin5Ls -> servicePredicateForTsKotlinLs
      TypeScriptServiceKind.TsGoProxy -> servicePredicateForTsGo
    }
  }

  override fun initializeTestMode(): HybridTestMode =
    if (serviceKind == TypeScriptServiceKind.None) {
      HybridTestMode.BasePlatform
    }
    else {
      HybridTestMode.CodeInsightFixture
    }

  /** A TypeScript-Go service, or TSKotlin, a port of TypeScript-Go. These kinds read the `.tsgo` test data, when it exists. */
  protected val usesTsGoTestData: Boolean
    get() = serviceKind == TypeScriptServiceKind.TsGoProxy
            || serviceKind == TypeScriptServiceKind.TsKotlin
            || serviceKind == TypeScriptServiceKind.TsKotlinLs

  override val testDataRoot: String
    get() = Angular2TestUtil.getBaseTestDataPath()

  override val defaultDependencies: Map<String, String> =
    mapOf("@angular/core" to "*")

  override val defaultExtension: String
    get() = "ts"

  /**
   * The infixes of the test data files of [serviceKind], in the order of the lookup.
   * The list is empty when the kind reads only the default files.
   */
  protected val serviceKindInfixes: List<String>
    get() = when {
      usesTsGoTestData -> listOf("tsgo")
      serviceKind == TypeScriptServiceKind.TsKotlin5 -> listOf("tskotlin5")
      serviceKind == TypeScriptServiceKind.TsKotlin5Ls -> listOf("tskotlin5ls", "tskotlin5")
      else -> emptyList()
    }

  override val defaultDirName: String
    get() = serviceKindInfixes.firstNotNullOfOrNull { infix ->
      "$testName.$infix".takeIf { File("$testDataPath/$it").exists() }
    } ?: testName

  override fun getDefaultConfigureFileName(extension: String): String =
    serviceKindInfixes.firstNotNullOfOrNull { infix ->
      "$testName.$infix.$extension".takeIf { File("$testDataPath/$it").exists() }
    } ?: super.getDefaultConfigureFileName(extension)

  override fun getGoldFileName(forcedGoldFileName: String?, testFileExt: String): String {
    val goldFileName = super.getGoldFileName(forcedGoldFileName, testFileExt)
    val lastIndex = goldFileName.lastIndexOf('.')
    return serviceKindInfixes.firstNotNullOfOrNull { infix ->
      "${goldFileName.substring(0, lastIndex)}.$infix${goldFileName.substring(lastIndex)}"
        .takeIf { File("$testDataPath/$it").exists() }
    } ?: goldFileName
  }

  override fun getCodeCompletionExpectedItemsFileNameInfix(prefix: String, suffix: String): String =
    serviceKindInfixes.firstOrNull { infix -> File("$testDataPath/${prefix}.$infix${suffix}").exists() }
      ?.let { ".$it" } ?: ""

  override fun setUp() {
    Assume.assumeTrue("Skipping test because of @${serviceKind.skipTestAnnotationClass.simpleName} annotation",
                      javaClass.getMethod(name).annotations.none { it.annotationClass == serviceKind.skipTestAnnotationClass })
    super.setUp()

    myFixture.project.replaceService(
      Angular2CliComponentGenerator::class.java,
      Angular2CliComponentGeneratorMockImpl(project),
      testRootDisposable
    )
    Registry.get("ast.loading.filter").setValue(false, testRootDisposable)
  }

  override fun beforeConfiguredTest(configuration: TestConfiguration) {
    if (serviceKind == TypeScriptServiceKind.None) return
    configureAngularSettingsService(project, testRootDisposable, AngularServiceSettings.AUTO)
    val service = TypeScriptServiceTestMixin.setUpTypeScriptService(
      myFixture,
      explicitServicePathOverride = when (serviceKind) {
        TypeScriptServiceKind.TsKotlin5 -> TypeScriptServiceInstaller.install(TS_KOTLIN5_SERVER_VERSION)
        else -> TypeScriptServiceFixture.getExplicitTypeScriptServicePath()
      },
      tsKotlin = serviceKind == TypeScriptServiceKind.TsKotlin || serviceKind == TypeScriptServiceKind.TsKotlin5,
      tsKotlinEngine = when (serviceKind) {
        TypeScriptServiceKind.TsKotlin, TypeScriptServiceKind.TsKotlinLs -> "tskotlin7"
        TypeScriptServiceKind.TsKotlin5, TypeScriptServiceKind.TsKotlin5Ls -> "tskotlin5"
        else -> null
      },
      servicePredicate = serverPredicate
    )
    thisLogger().info("Using $service for the test")
    when (serviceKind) {
      TypeScriptServiceKind.TsNode,
      TypeScriptServiceKind.TsKotlin5,
        -> {
        (service as TypeScriptServerServiceImpl).assertProcessStarted()
        runInEdtAndWait {
          waitEmptyServiceQueueForService(service)
        }
      }
      TypeScriptServiceKind.TsKotlin,
      TypeScriptServiceKind.TsGoProxy,
        -> {
        triggerLspServerInit(project, TypeScriptGoLspIntegrationProvider::class.java,
                             TypeScriptGoLspClientDescriptor(project))
      }
      TypeScriptServiceKind.TsKotlinLs,
      TypeScriptServiceKind.TsKotlin5Ls,
      TypeScriptServiceKind.None -> {}
    }

    if (configuration.configurators.any { it is Angular2TsConfigFile }) {
      TypeScriptServerServiceImpl.requireTSConfigsForTypeEvaluation(
        testRootDisposable,
        myFixture.tempDirFixture.getFile("tsconfig.json")!!)
    }
    runInEdtAndWait {
      FileDocumentManager.getInstance().saveAllDocuments()
    }
  }

  override fun afterConfiguredTest(configuration: TestConfiguration) {
  }

  protected fun checkHighlightingAndQuickFix(
    vararg modules: Angular2TestModule,
    quickFixName: String,
    dir: Boolean = false,
    extension: String = "ts",
    configureFileName: String = getDefaultConfigureFileName(extension),
    inspections: Collection<Class<out LocalInspectionTool>> = emptyList(),
  ) = doConfiguredTest(*modules, dir = dir, extension = extension, configureFileName = configureFileName, checkResult = true) {
    enableInspections(inspections)
    this.checkHighlighting(true, false, true)
    this.launchAction(findSingleIntention(quickFixName))
  }

  private fun triggerLspServerInit(
    project: Project,
    providerClass: Class<out LspIntegrationProvider>,
    descriptor: LspClientDescriptor,
  ) {
    val getServer = {
      LspClientManager.getInstance(project)
        .getClients(providerClass)
        .firstOrNull()
        .let { it as? LspClientImpl }
    }

    val state = getServer()?.state
    if (state == null) {
      LspClientManagerImpl.getInstanceImpl(project)
        .ensureClientStarted(providerClass, descriptor)
    }
    else {
      return
    }
    val isEDT = ApplicationManager.getApplication().isDispatchThread
    val start = System.currentTimeMillis()
    while (System.currentTimeMillis() - start < 4000) {
      val state = getServer()?.state
      if (state != null)
        return
      if (isEDT) {
        dispatchAllEventsInIdeEventQueue()
      }
      Thread.sleep(10)
    }

    if (application.isUnitTestMode)
      throw IllegalStateException("Server didn't initialize in 4000 ms")
  }

  companion object {
    /** The version of the TSNode server of [TypeScriptServiceKind.TsKotlin5]. */
    private const val TS_KOTLIN5_SERVER_VERSION = "5.9.3"

    /** The test-only system property: a comma list of kind names. When it is set, [data] gives only these kinds. */
    private const val SERVICE_MODES_PROPERTY = "typescript.test.service.modes"

    @com.intellij.testFramework.Parameterized.Parameters(name = "ServiceKind={0}")
    @JvmStatic
    fun data(clazz: Class<*>): Collection<Any> {
      val selectedKinds = System.getProperty(SERVICE_MODES_PROPERTY)?.takeIf { it.isNotBlank() }
        ?.split(',')
        ?.map { it.trim() }
        ?.toSet()
      return TypeScriptServiceKind.entries
        .filter { clazz.getAnnotation(it.annotationClass.java) != null }
        .filter { selectedKinds == null || it.name in selectedKinds }
        .map { arrayOf<Any>(it) }
    }

    @Parameterized.Parameters
    @JvmStatic
    fun data(): Collection<Any> = emptyList()
  }
}