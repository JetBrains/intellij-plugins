package org.jetbrains.qodana.inspectionKts.kotlin.script

import com.intellij.codeInsight.daemon.DaemonCodeAnalyzer
import com.intellij.ide.plugins.PluginManager
import com.intellij.ide.plugins.PluginManagerCore
import com.intellij.ide.plugins.PluginMainDescriptor
import com.intellij.ide.plugins.cl.PluginClassLoader
import com.intellij.idea.AppMode
import com.intellij.lang.LanguageParserDefinitions
import com.intellij.openapi.application.PathManager
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.components.serviceIfCreated
import com.intellij.openapi.extensions.PluginDescriptor
import com.intellij.openapi.progress.checkCanceled
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.StandardFileSystems
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiClassOwner
import com.intellij.psi.impl.PsiManagerEx.getInstanceEx
import com.intellij.psi.search.NonClasspathDirectoriesScope
import com.intellij.util.application
import com.intellij.util.io.URLUtil
import com.intellij.util.lang.MultiParentClassLoaderSupport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import org.jetbrains.kotlin.idea.base.plugin.artifacts.KotlinArtifacts
import org.jetbrains.qodana.inspectionKts.core.CustomPluginsForKtsClasspathProvider
import org.jetbrains.qodana.inspectionKts.core.InspectionKtsRegistry
import org.jetbrains.qodana.inspectionKts.core.InspectionKtsSettings
import java.io.File
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.ArrayDeque
import kotlin.io.path.Path
import kotlin.io.path.isDirectory
import kotlin.io.path.isRegularFile
import kotlin.io.path.name
import kotlin.io.path.pathString
import kotlin.script.experimental.jvm.util.scriptCompilationClasspathFromContext

private fun isInspectionKtsResolveDisabled(project: Project): Boolean {
  return application.isHeadlessEnvironment ||
         InspectionKtsSettings.getInstance(project).disableInspectionKtsResolve
}

internal fun inspectionKtsClasspathProvider(project: Project, doInitialize: Boolean): InspectionKtsClasspathProvider {
  if (isInspectionKtsResolveDisabled(project)) {
    return InspectionKtsClasspathProvider.empty()
  }
  if (doInitialize) {
    return InspectionKtsClasspathProviderServiceImpl.getInstance(project).provider
  }
  return InspectionKtsClasspathProviderServiceImpl.getInstanceIfCreated(project)?.provider ?: InspectionKtsClasspathProvider.empty()
}

internal interface InspectionKtsClasspathProvider {
  companion object {
    fun empty(): InspectionKtsClasspathProvider {
      return object : InspectionKtsClasspathProvider {
        override fun collectClassPath(): List<File> = emptyList()
        override fun currentDependenciesScope(): InspectionKtsDependenciesScope? = null
      }
    }
  }

  fun collectClassPath(): List<File>

  fun currentDependenciesScope(): InspectionKtsDependenciesScope?
}

@Service(Service.Level.PROJECT)
private class InspectionKtsClasspathProviderServiceImpl(private val project: Project, scope: CoroutineScope) {
  companion object {
    fun getInstance(project: Project): InspectionKtsClasspathProviderServiceImpl = project.service()

    fun getInstanceIfCreated(project: Project): InspectionKtsClasspathProviderServiceImpl? = project.serviceIfCreated()
  }

  private val appLevelClasspathHolder = InspectionKtsClasspathHolder.getInstance()
  val provider: InspectionKtsClasspathProvider
    get() = appLevelClasspathHolder.provider

  init {
    scope.launch(Dispatchers.Default) {
      appLevelClasspathHolder.dependenciesScopeWasUpdated.collect {
        getInstanceEx(project).dropResolveCaches()
        DaemonCodeAnalyzer.getInstance(project).restart("InspectionKtsClasspathProviderServiceImpl.dependenciesScopeWasUpdated")
      }
    }
  }

}

@Service(Service.Level.APP)
private class InspectionKtsClasspathHolder(scope: CoroutineScope) {
  companion object {
    fun getInstance(): InspectionKtsClasspathHolder = service()
  }

  private val _dependenciesScope = MutableStateFlow<InspectionKtsDependenciesScope?>(null)
  val dependenciesScopeWasUpdated = _dependenciesScope.drop(1).map { }

  private val initializeDependenciesTask = scope.launch(context = Dispatchers.Default, start = CoroutineStart.LAZY) {
    val dependenciesRoots = collectDependenciesRoots()
    val dependenciesScope = collectDependenciesScope()
    _dependenciesScope.value = InspectionKtsDependenciesScope(dependenciesRoots, dependenciesScope)
  }

  val provider = object : InspectionKtsClasspathProvider {
    override fun collectClassPath(): List<File> = classPath

    override fun currentDependenciesScope(): InspectionKtsDependenciesScope? {
      initializeDependenciesTask.start()
      return _dependenciesScope.value
    }
  }

  private val classPath: List<File> by lazy {
    val useAllDistributionForDependencies = InspectionKtsRegistry.useAllDistributionForInspectionKtsDependencies ||
                                            PluginManagerCore.isRunningFromSources()
    val classPath = mutableSetOf<File>()

    val platformClassLoader: ClassLoader = application::class.java.classLoader

    val dependencyClassLoaders = collectClassLoaderClosure(
      pluginAndContentModuleClassLoadersFor(InspectionKtsRegistry::class.java)
    )
    val pluginsWithLanguageParserClassLoaders = LanguageParserDefinitions.INSTANCE.point?.extensionList?.mapNotNull { it.instance.javaClass.classLoader }
    val distributionPluginsClassLoaders = PluginManager.getPlugins()
      .filter { useAllDistributionForDependencies || !it.isJetBrainsOrBundledPlugin }.map { it.classLoader }
    val customPluginClassLoaders = CustomPluginsForKtsClasspathProvider.provide().map { it.classLoader }

    listOf(
      listOf(platformClassLoader),
      dependencyClassLoaders,
      pluginsWithLanguageParserClassLoaders ?: emptyList(),
      distributionPluginsClassLoaders,
      customPluginClassLoaders
    ).flatten().toSet().forEach { classLoader ->
      val jars = when {
        useAllDistributionForDependencies -> scriptCompilationClasspathFromContext(classLoader = classLoader, wholeClasspath = true)
        classLoader is PluginClassLoader -> pluginJars(classLoader)
        else -> platformJars(classLoader)
      }
      classPath.addAll(jars)
    }

    val kotlinClasspath = listOf(KotlinArtifacts.kotlinReflect, KotlinArtifacts.kotlinStdlib, KotlinArtifacts.kotlinScriptRuntime)
    classPath.addAll(kotlinClasspath)

    // find jars for some classes explicitly
    val pinnedPsiModuleJars = listOf(
      PsiClassOwner::class.java,
    ).mapNotNull { PathManager.getJarForClass(it)?.toFile() }
    classPath.addAll(pinnedPsiModuleJars)

    classPath.toList()
  }

  private suspend fun collectDependenciesRoots(): Set<VirtualFile> {
    val compiledFromSourcesRoot = if (AppMode.isRunningFromDevBuild() || PluginManagerCore.isRunningFromSources()) {
      commonRoot(classPath)
    } else {
      null
    }
    checkCanceled()
    val homePath = runInterruptible(Dispatchers.IO) {
      StandardFileSystems.local().findFileByPath(PathManager.getHomePath())
    }
    checkCanceled()
    val configPath = runInterruptible(Dispatchers.IO) {
      StandardFileSystems.local().findFileByPath(PathManager.getConfigPath())
    }
    return setOfNotNull(homePath, configPath, compiledFromSourcesRoot)
  }

  private suspend fun collectDependenciesScope(): NonClasspathDirectoriesScope {
    val dependencies = classPath.mapNotNull { file ->
      val nioFile = file.toPath()
      checkCanceled()
      val virtualFile = when {
        nioFile.isDirectory() -> StandardFileSystems.local().findFileByPath(nioFile.pathString)
        nioFile.isRegularFile() -> StandardFileSystems.jar().findFileByPath(nioFile.pathString + URLUtil.JAR_SEPARATOR)
        else -> null
      }
      virtualFile
    }
    return NonClasspathDirectoriesScope(dependencies)
  }
}

private fun pluginJars(pluginClassLoader: PluginClassLoader): List<File> {
  val plugin = pluginClassLoader.pluginDescriptor

  // blacklist: ignore some stuff from specific plugins
  fun isPluginAdditionalJarAccepted(jarName: String): Boolean {
    if (!jarName.endsWith(".jar")) return true

    val pluginId = plugin.pluginId.idString
    val isJavaPlugin = pluginId == "com.intellij.java"
    val isKotlinPlugin = pluginId == "org.jetbrains.kotlin"
    val isDatabasePlugin = pluginId == "com.intellij.database"
    val isYamlPlugin = pluginId == "org.jetbrains.plugins.yaml"
    return when {
      isJavaPlugin -> {
        // Java PSI
        jarName.contains("java-impl-frontend") ||
        jarName.contains("frontback")
      }
      isKotlinPlugin -> {
        jarName.contains("intellij.libraries.kotlinc.kotlin.compiler.common") || // Kotlin PSI
        jarName.contains("kotlinc.high-level-api") || // Semantics of Kotlin PSI (old JAR naming)
        jarName.contains("kotlinc.analysis.api") || // Semantics of Kotlin PSI (old JAR naming)
        jarName.contains("kotlinc.kotlin.analysis.api") // Kotlin PSI and its semantics
      }
      isYamlPlugin -> {
        jarName.contains("intellij.yaml") // YAML PSI
      }
      else -> true
    }
  }

  val pluginJars = pluginClassLoader.files.toSet()

  val pluginXmlPath = pluginClassLoader.getResource("META-INF/plugin.xml")?.let { pluginXml ->
    Path(URLDecoder.decode(pluginXml.path.substringAfterLast(":"), StandardCharsets.UTF_8)).toAbsolutePath()
  }

  val (pluginMainJar, pluginRestJars) = pluginJars.partition { jar ->
    pluginXmlPath != null && pluginXmlPath.toString().startsWith(jar.toString())
  }
  val pluginAdditionalJars = pluginRestJars.filter { jar -> isPluginAdditionalJarAccepted(jar.name) }

  return (pluginMainJar + pluginAdditionalJars).map { it.toFile() }
}

private fun platformJars(classLoader: ClassLoader): List<File> {

  fun isPlatformJarAccepted(jarName: String): Boolean {
    return !jarName.endsWith(".jar") ||
           jarName.contains("util") ||
           jarName.contains("app") ||
           jarName.contains("annotation", ignoreCase = true) ||
           jarName.contains("analysis") ||
           jarName.contains("platform.core") ||
           jarName.contains("psi")
  }

  return scriptCompilationClasspathFromContext(classLoader = classLoader, wholeClasspath = true).filter { isPlatformJarAccepted(it.name) }
}

/**
 * Breadth-first traversal of the multi-parent classloader hierarchy starting from [roots],
 * returning every reachable classloader (roots included, de-duplicated). Used to reach the
 * platform/Java/Kotlin PSI module classloaders a plugin module depends on.
 */
private fun collectClassLoaderClosure(roots: Collection<ClassLoader>): List<ClassLoader> {
  val visited = LinkedHashSet<ClassLoader>()
  val queue = ArrayDeque<ClassLoader>(roots)
  while (queue.isNotEmpty()) {
    val classLoader = queue.removeFirst()
    if (!visited.add(classLoader)) continue
    (classLoader as? MultiParentClassLoaderSupport)?.collectDirectParents(queue)
  }
  return visited.toList()
}

private fun pluginAndContentModuleClassLoadersFor(pluginClass: Class<*>): List<ClassLoader> {
  val classLoader = pluginClass.classLoader
  val plugin = PluginManagerCore.plugins
    .filterIsInstance<PluginMainDescriptor>()
    .firstOrNull { descriptor ->
      descriptor.pluginClassLoader == classLoader || descriptor.contentModules.any { it.pluginClassLoader == classLoader }
    }
  return plugin?.pluginAndContentModuleClassLoaders() ?: listOf(classLoader)
}

private fun PluginMainDescriptor.pluginAndContentModuleClassLoaders(): List<ClassLoader> {
  return buildList {
    pluginClassLoader?.let(::add)
    contentModules.mapNotNullTo(this) { it.pluginClassLoader }
  }
}

private val PluginDescriptor.isJetBrainsOrBundledPlugin: Boolean
  get() = isBundled || vendor?.contains("jetbrains", ignoreCase = true) ?: false

private suspend fun commonRoot(dependenciesJars: List<File>): VirtualFile? {
  if (dependenciesJars.isEmpty()) return null

  val pathLists: List<List<String>> = dependenciesJars
    .map { it.absolutePath.split(File.separator).filter { part -> part.isNotEmpty() } }

  val minSize = pathLists.minOf { it.size }

  val commonRoot: MutableList<String> = mutableListOf()
  for (i in 0 until minSize) {
    checkCanceled()
    val currentPart = pathLists[0][i]
    if (pathLists.all {
        checkCanceled()
        it[i] == currentPart
      }) {
      commonRoot.add(currentPart)
    } else {
      break
    }
  }
  if (commonRoot.isEmpty()) return null

  val rootFile = File(File.separator + commonRoot.joinToString(File.separator))
  val root = runInterruptible(Dispatchers.IO) {
    StandardFileSystems.local().findFileByPath(rootFile.path) ?: return@runInterruptible null
  }
  return root
}
