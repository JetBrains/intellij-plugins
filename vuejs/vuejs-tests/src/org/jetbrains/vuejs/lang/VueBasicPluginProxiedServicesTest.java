// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.lang;

import com.intellij.lang.Language;
import com.intellij.openapi.fileTypes.PlainTextLanguage;
import com.intellij.serviceContainer.ContainerUtilKt;
import com.intellij.testFramework.junit5.TestApplication;
import kotlin.LazyKt;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.vuejs.lang.html.lexer.VueStyleLanguageSupport;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * JetBrains Light moves between the light and the smart mode without a restart, and the plugin {@code org.jetbrains.plugins.vue} then
 * overrides the open defaults of {@code intellij.vuejs.common}. A caller can keep a default from the light mode. A proxy forwards that
 * default to the override. The checks make sure that each default is in {@code proxied-services.list} and that the generator can make a
 * proxy for each key.
 * <p>
 * The test is in Java, because the proxy generator is Kotlin {@code internal}.
 */
@TestApplication
@SuppressWarnings("KotlinInternalInJava")
public class VueBasicPluginProxiedServicesTest {
  /** The open defaults of {@code intellij.vuejs.common} that the plugin {@code org.jetbrains.plugins.vue} overrides, to the class of each default. */
  private static final List<List<String>> OVERRIDDEN_DEFAULTS = List.of(
    List.of("org.jetbrains.vuejs.lang.VuePsiResolveSupport", "org.jetbrains.vuejs.lang.VueDefaultPsiResolveSupport"),
    List.of("org.jetbrains.vuejs.lang.html.lexer.VueStyleLanguageSupport",
            "org.jetbrains.vuejs.lang.html.lexer.VueDefaultStyleLanguageSupport")
  );

  @Test
  public void everyOverriddenDefaultOfTheBasicModuleIsListed() {
    assertThat(ContainerUtilKt.getProxiedServicesList()).containsAll(OVERRIDDEN_DEFAULTS.stream().map(it -> it.get(0)).toList());
  }

  @Test
  public void eachListedServiceIsProxied() throws ReflectiveOperationException {
    for (List<String> keyAndDefault : OVERRIDDEN_DEFAULTS) {
      String keyName = keyAndDefault.get(0);
      Class<?> key = Class.forName(keyName);
      Object proxy = proxyOf(key, newInstance(keyAndDefault.get(1)));
      assertThat(proxy).isInstanceOf(key).isInstanceOf(com.intellij.serviceContainer.ServiceProxyInstrumentation.class);
      assertThat(proxy.getClass().getName()).startsWith(keyName + "$Proxy");
    }
  }

  @Test
  public void aProxyForwardsAndResets() {
    VueStyleLanguageSupport light = styleLang -> PlainTextLanguage.INSTANCE;
    VueStyleLanguageSupport smart = styleLang -> Language.ANY;
    VueStyleLanguageSupport proxy = proxyOf(VueStyleLanguageSupport.class, light);
    assertSame(PlainTextLanguage.INSTANCE, proxy.styleLanguage(null));

    setForwarding(proxy, smart);
    assertSame(Language.ANY, proxy.styleLanguage(null));

    setForwarding(proxy, null);
    assertSame(PlainTextLanguage.INSTANCE, proxy.styleLanguage(null));
  }

  /** Creates the default {@code className}. Each default is an internal class with a constructor without parameters. */
  private static @NotNull Object newInstance(@NotNull String className) throws ReflectiveOperationException {
    var constructor = Class.forName(className).getDeclaredConstructor();
    constructor.setAccessible(true);
    return constructor.newInstance();
  }

  private static <T> @NotNull T proxyOf(@NotNull Class<T> key, @NotNull Object delegate) {
    return com.intellij.serviceContainer.ServiceProxyGenerator.INSTANCE.createInstance(key, delegate);
  }

  /** Makes the proxy forward to {@code target}, or to its own delegate again for {@code null}, as the container does on a move. */
  private static void setForwarding(@NotNull Object proxy, @Nullable Object target) {
    var instrumentation = (com.intellij.serviceContainer.ServiceProxyInstrumentation)proxy;
    instrumentation.setForwarding(target == null ? null : LazyKt.lazyOf(target));
  }
}
