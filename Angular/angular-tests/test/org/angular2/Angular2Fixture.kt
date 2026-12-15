// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2

import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.javascript.testFramework.web.WebFrameworkFixture
import com.intellij.lang.javascript.waitEmptyServiceQueueForService
import com.intellij.lang.typescript.compiler.TypeScriptService
import com.intellij.lang.typescript.compiler.languageService.TypeScriptServerServiceImpl
import com.intellij.lang.typescript.editing.TypeScriptServiceInlayHintsService
import com.intellij.lang.typescript.lsp.TypeScriptGoLspClientDescriptor
import com.intellij.lang.typescript.lsp.TypeScriptGoLspIntegrationProvider
import com.intellij.lang.typescript.service.TypeScriptServiceFixture
import com.intellij.lang.typescript.service.TypeScriptServiceInstaller
import com.intellij.lang.typescript.tsc.TypeScriptServiceTestMixin
import com.intellij.lang.typescript.tsc.defaultServicePredicate
import com.intellij.lang.typescript.tsc.servicePredicateForTsGo
import com.intellij.lang.typescript.tsc.servicePredicateForTsKotlinLs
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.project.Project
import com.intellij.platform.lsp.api.LspClientDescriptor
import com.intellij.platform.lsp.api.LspClientManager
import com.intellij.platform.lsp.api.LspIntegrationProvider
import com.intellij.platform.lsp.impl.LspClientImpl
import com.intellij.platform.lsp.impl.LspClientManagerImpl
import com.intellij.polySymbols.testFramework.HybridFixtureContext
import com.intellij.polySymbols.testFramework.HybridTestMode
import com.intellij.polySymbols.testFramework.hybridFixture
import com.intellij.testFramework.PlatformTestUtil.dispatchAllEventsInIdeEventQueue
import com.intellij.testFramework.TeamCityLogger
import com.intellij.testFramework.junit5.fixture.TestFixture
import com.intellij.testFramework.junit5.fixture.testFixture
import com.intellij.testFramework.replaceService
import com.intellij.testFramework.runInEdtAndWait
import com.intellij.util.application
import org.angular2.codeInsight.refactoring.Angular2CliComponentGeneratorMockImpl
import org.angular2.lang.expr.service.Angular2TypeScriptService
import org.angular2.lang.expr.service.isAngularTypeScriptServiceEnabled
import org.angular2.options.AngularServiceSettings
import org.angular2.options.configureAngularSettingsService
import org.angular2.refactoring.extractComponent.Angular2CliComponentGenerator
import org.jetbrains.annotations.TestOnly
import org.junit.jupiter.api.Assumptions
import org.junit.jupiter.api.extension.ExtensionContext
import org.junit.jupiter.params.ParameterizedClass
import org.junit.jupiter.params.provider.AnnotationBasedArgumentsProvider
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.ArgumentsSource
import org.junit.jupiter.params.support.ParameterDeclarations
import java.io.File
import java.util.stream.Stream
import kotlin.reflect.KClass

/**
 * Skips the test method when the class runs with [TypeScriptServiceKind.None].
 */
@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.FUNCTION)
annotation class SkipNoService

/**
 * Skips the test method when the class runs with [TypeScriptServiceKind.TsNode].
 */
@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.FUNCTION)
annotation class SkipTsNode

/**
 * Skips the test method when the class runs with [TypeScriptServiceKind.TsKotlin].
 */
@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.FUNCTION)
annotation class SkipTsKotlin

/**
 * Skips the test method when the class runs with [TypeScriptServiceKind.TsKotlinLs].
 */
@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.FUNCTION)
annotation class SkipTsKotlinLs

/**
 * Skips the test method when the class runs with [TypeScriptServiceKind.TsKotlin5].
 */
@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.FUNCTION)
annotation class SkipTsKotlin5

/**
 * Skips the test method when the class runs with [TypeScriptServiceKind.TsKotlin5Ls].
 */
@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.FUNCTION)
annotation class SkipTsKotlin5Ls

/**
 * Skips the test method when the class runs with [TypeScriptServiceKind.TsGoProxy].
 */
@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.FUNCTION)
annotation class SkipTsGoProxy

/**
 * The TypeScript service that an Angular test runs with. [skipTestAnnotationClass] marks a test method that this kind skips.
 */
enum class TypeScriptServiceKind(val skipTestAnnotationClass: KClass<out Annotation>) {
  None(SkipNoService::class),
  TsNode(SkipTsNode::class),
  TsKotlin(SkipTsKotlin::class),
  TsKotlinLs(SkipTsKotlinLs::class),

  /**
   * The TSNode server of TypeScript 5.9.3 with the Angular plugin runs, and the TSKotlin engine `tskotlin5` gives the types.
   * The kind reads a file with the `.tskotlin5` infix, and then the default (TSNode) file. It never reads a `.tsgo` file.
   *
   * The default files hold the results of the bundled TypeScript 6.0.3.
   * A `.tskotlin5` file holds a result of the TypeScript 5.9.3 era from before commit `1bf19e9f2ed4e`,
   * or the actual result of the 5.x engine when it differs from TSNode.
   */
  TsKotlin5(SkipTsKotlin5::class),

  /**
   * The TSKotlin language service runs on the TSKotlin engine `tskotlin5`. No TSNode server runs.
   * The kind reads a file with the `.tskotlin5ls` infix, then the `.tskotlin5` file, and then the default file.
   * It never reads a `.tsgo` file.
   */
  TsKotlin5Ls(SkipTsKotlin5Ls::class),
  TsGoProxy(SkipTsGoProxy::class),

  ;

  /**
   * `true` for a TypeScript-Go service, or for TSKotlin, a port of TypeScript-Go. These kinds read the `.tsgo` test data, when it exists.
   */
  val usesTsGoTestData: Boolean
    get() = this == TsGoProxy || this == TsKotlin || this == TsKotlinLs

  /**
   * `true` for a kind that runs all tests in the aggregator on TeamCity.
   * The aggregator runs the other kinds only for an essential class, see [TestServiceKinds.essential].
   * This keeps the Safe Push checks short.
   */
  val runsInAggregator: Boolean
    get() = when (this) {
      None, TsNode, TsKotlin, TsKotlinLs -> true
      TsKotlin5, TsKotlin5Ls, TsGoProxy -> false
    }

  /**
   * The infixes of the test data files of the kind, in the order of the lookup.
   * The list is empty when the kind reads only the default files.
   */
  val testDataInfixes: List<String>
    get() = when {
      usesTsGoTestData -> listOf("tsgo")
      this == TsKotlin5 -> listOf("tskotlin5")
      this == TsKotlin5Ls -> listOf("tskotlin5ls", "tskotlin5")
      else -> emptyList()
    }
}

/**
 * Runs the test class once for each [TypeScriptServiceKind] in [value].
 * The class takes the kind as its constructor parameter and passes it to [angular2Fixture].
 * A test method with the `Skip*` annotation of a kind, for example [SkipTsKotlin], aborts for this kind.
 *
 * The test-only system property `typescript.test.service.modes` is a comma list of kind names.
 * When it is set, the class runs only with these kinds.
 * Without the property, the aggregator on TeamCity runs only the kinds with [TypeScriptServiceKind.runsInAggregator].
 * An [essential] class runs with all kinds of [value] also in the aggregator.
 *
 * A class with a second parameter declares its own `@ParameterizedClass` and `@MethodSource` instead.
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
@ParameterizedClass(name = "ServiceKind={0}")
@ArgumentsSource(TestServiceKindsProvider::class)
annotation class TestServiceKinds(vararg val value: TypeScriptServiceKind, val essential: Boolean = false)

private const val SERVICE_MODES_PROPERTY = "typescript.test.service.modes"

/**
 * Returns the kinds of [kinds] that the system property `typescript.test.service.modes` selects.
 * Without the property, the aggregator on TeamCity gets only the kinds with [TypeScriptServiceKind.runsInAggregator].
 * For an [essential] test, the aggregator gets all [kinds].
 */
fun selectedServiceKinds(kinds: Collection<TypeScriptServiceKind>, essential: Boolean = false): List<TypeScriptServiceKind> {
  val selectedKinds = System.getProperty(SERVICE_MODES_PROPERTY)?.takeIf { it.isNotBlank() }
    ?.split(',')
    ?.map { it.trim() }
    ?.toSet()
  if (selectedKinds != null) {
    return kinds.filter { it.name in selectedKinds }
  }
  if (!essential && TeamCityLogger.isUnderTC && System.getProperty("idea.is.aggregator").toBoolean()) {
    return kinds.filter { it.runsInAggregator }
  }
  return kinds.toList()
}

@Suppress("SSBasedInspection")
internal class TestServiceKindsProvider : AnnotationBasedArgumentsProvider<TestServiceKinds>() {
  override fun provideArguments(
    parameters: ParameterDeclarations,
    context: ExtensionContext,
    annotation: TestServiceKinds,
  ): Stream<out Arguments> =
    selectedServiceKinds(annotation.value.toList(), annotation.essential).map { Arguments.of(it) }.stream()
}

/**
 * Creates an [Angular2Fixture]. It is the JUnit 6 replacement of the JUnit 3 base `Angular2TestCase`.
 * Declare the result as an instance property, so that each test gets its own fixture.
 *
 * [testCasePath] is the directory under the Angular test data root. [serviceKind] is the parameter of the [TestServiceKinds] class.
 */
@TestOnly
fun angular2Fixture(
  testCasePath: String,
  serviceKind: TypeScriptServiceKind,
): TestFixture<Angular2Fixture> =
  angular2Fixture(serviceKind) { Angular2Fixture(it, testCasePath, serviceKind) }

/**
 * Creates a sub-fixture of [Angular2Fixture] with [create].
 * Each test gets a new project with [HybridTestMode.CodeInsightFixture], for each [serviceKind].
 *
 * The fixture aborts the test before it creates the project when the test method has the `Skip*` annotation of [serviceKind].
 */
@TestOnly
fun <T : Angular2Fixture> angular2Fixture(
  serviceKind: TypeScriptServiceKind,
  create: (context: HybridFixtureContext) -> T,
): TestFixture<T> =
  testFixture("angular2Fixture") { context ->
    val skipAnnotation = serviceKind.skipTestAnnotationClass
    Assumptions.assumeFalse(context.extensionContext.requiredTestMethod.isAnnotationPresent(skipAnnotation.java)) {
      "Skipping test because of @${skipAnnotation.simpleName} annotation"
    }
    val fixture = hybridFixture({ HybridTestMode.CodeInsightFixture }, create).init()
    initialized(fixture) {}
  }

/**
 * The fixture of the Angular code insight tests: a [WebFrameworkFixture] with the Angular test data root and the `ts` extension.
 * The fixture replaces the CLI component generator with a mock, disables the AST loading filter,
 * and starts the TypeScript service of [serviceKind] before each configured test.
 *
 * The fixture prefers a test data file with an infix of [TypeScriptServiceKind.testDataInfixes] when it exists.
 * Call a member from a background thread.
 */
@TestOnly
open class Angular2Fixture(
  context: HybridFixtureContext,
  testCasePath: String,
  val serviceKind: TypeScriptServiceKind,
) : WebFrameworkFixture(
  context,
  testDataRoot = Angular2TestUtil.getBaseTestDataPath(),
  testCasePath = testCasePath,
  defaultExtension = "ts",
  defaultDependencies = mapOf("@angular/core" to "*"),
) {

  private val serverPredicate: (TypeScriptService) -> Boolean
    get() = when (serviceKind) {
      TypeScriptServiceKind.None,
      TypeScriptServiceKind.TsNode,
      TypeScriptServiceKind.TsKotlin5 -> {
        // The Angular service does not support Angular 8 and older. For these versions, the plain TypeScript service handles the file.
        val file = fixture.file?.virtualFile
        if (file == null || isAngularTypeScriptServiceEnabled(project, file))
          { service: TypeScriptService -> service is Angular2TypeScriptService }
        else
          defaultServicePredicate
      }
      TypeScriptServiceKind.TsKotlin -> servicePredicateForTsGo
      TypeScriptServiceKind.TsKotlinLs,
      TypeScriptServiceKind.TsKotlin5Ls -> servicePredicateForTsKotlinLs
      TypeScriptServiceKind.TsGoProxy -> servicePredicateForTsGo
    }

  /** A TypeScript-Go service, or TSKotlin, a port of TypeScript-Go. These kinds read the `.tsgo` test data, when it exists. */
  val usesTsGoTestData: Boolean
    get() = serviceKind.usesTsGoTestData

  /**
   * The infixes of the test data files of [serviceKind], in the order of the lookup.
   * The list is empty when the kind reads only the default files.
   */
  val serviceKindInfixes: List<String>
    get() = serviceKind.testDataInfixes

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
    super.setUp()
    project.replaceService(
      Angular2CliComponentGenerator::class.java,
      Angular2CliComponentGeneratorMockImpl(project),
      testRootDisposable
    )
    disableAstLoadingFilter()
    // The test runs off the EDT, so the EDT resizes the configured editor at once. The scrolling listener then requests the inlay hints
    // during the setup of the project and the TypeScript service.
    TypeScriptServiceInlayHintsService.disableScrollingListener(testRootDisposable)
    if (serviceKind != TypeScriptServiceKind.None) {
      // The test runs off the EDT, so a roots change can look up the TypeScript service before its setup, or when the module is disposed.
      // The test interpreter lives as long as the project, so the lookup does not find a global TypeScript package.
      TypeScriptServiceTestMixin.configureNodeInterpreter(fixture, disposable = fixture.projectDisposable)
    }
  }

  override fun beforeConfiguredTest(configuration: TestConfiguration) {
    if (serviceKind == TypeScriptServiceKind.None) return
    configureAngularSettingsService(project, testRootDisposable, AngularServiceSettings.AUTO)
    // The configuration of the project can schedule a restart of the language services on the EDT.
    // The restart runs before the setup of the service, as in a test that runs on the EDT.
    runInEdtAndWait {
      dispatchAllEventsInIdeEventQueue()
    }
    val service = TypeScriptServiceTestMixin.setUpTypeScriptService(
      fixture,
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
        fixture.tempDirFixture.getFile("tsconfig.json")!!)
    }
    runInEdtAndWait {
      FileDocumentManager.getInstance().saveAllDocuments()
    }
  }

  /**
   * Checks the highlighting of the configured file, then applies the single intention [quickFixName] and checks the result.
   */
  fun checkHighlightingAndQuickFix(
    vararg modules: Angular2TestModule,
    quickFixName: String,
    dir: Boolean = false,
    extension: String = "ts",
    configureFileName: String = getDefaultConfigureFileName(extension),
    inspections: Collection<Class<out LocalInspectionTool>> = emptyList(),
  ): Unit =
    doConfiguredTest(*modules, dir = dir, extension = extension, configureFileName = configureFileName, checkResult = true) {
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

  private companion object {
    /** The version of the TSNode server of [TypeScriptServiceKind.TsKotlin5]. */
    const val TS_KOTLIN5_SERVER_VERSION = "5.9.3"
  }
}
