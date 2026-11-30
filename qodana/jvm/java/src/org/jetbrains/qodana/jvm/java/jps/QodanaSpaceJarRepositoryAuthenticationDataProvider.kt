package org.jetbrains.qodana.jvm.java.jps

import com.intellij.collaboration.auth.isSpacePrivatePackageUrl
import com.intellij.jarRepository.JarRepositoryAuthenticationDataProvider
import com.intellij.jarRepository.RemoteRepositoryDescription
import com.intellij.openapi.progress.runBlockingCancellable
import java.net.URI
import java.net.URISyntaxException

/**
 * The host that serves the private repositories of the monorepo since MRI-4576.
 *
 * The Cache Redirector is an authentication realm of its own. It answers `401` with
 * `WWW-Authenticate: Basic realm="cache-redirector"`, and it accepts the same JetBrains credentials as the Space
 * repository behind it. Its urls carry no `/p/<project>/<repository>` path, so [isSpacePrivatePackageUrl] rejects them.
 */
private const val CACHE_REDIRECTOR_HOST = "cache-redirector.jetbrains.com"

internal class QodanaSpaceJarRepositoryAuthenticationDataProvider : JarRepositoryAuthenticationDataProvider {
  override fun provideAuthenticationData(description: RemoteRepositoryDescription): JarRepositoryAuthenticationDataProvider.AuthenticationData? {
    val authFromEnv = provideAuthenticationFromEnv() ?: return null
    // the redirector host is known, so answer it without the request that isSpacePrivatePackageUrl makes
    if (hostOf(description.url) == CACHE_REDIRECTOR_HOST) {
      return authFromEnv
    }
    return runBlockingCancellable {
      if (isSpacePrivatePackageUrl(description.url)) authFromEnv else null
    }
  }

  private fun provideAuthenticationFromEnv(): JarRepositoryAuthenticationDataProvider.AuthenticationData? {
    val spaceUsername = System.getenv("JPS_SPACE_AUTH_USERNAME") ?: return null
    val spacePassword = System.getenv("JPS_SPACE_AUTH_PASSWORD") ?: return null
    return JarRepositoryAuthenticationDataProvider.AuthenticationData(spaceUsername, spacePassword)
  }
}

private fun hostOf(url: String): String? =
  try {
    URI(url).host
  }
  catch (_: URISyntaxException) {
    null
  }
