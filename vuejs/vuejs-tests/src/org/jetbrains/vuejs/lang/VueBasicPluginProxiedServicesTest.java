// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.lang;

import com.intellij.openapi.util.Pair;
import com.intellij.psi.util.PsiUtilCore;
import com.intellij.serviceContainer.ContainerUtilKt;
import com.intellij.testFramework.junit5.TestApplication;
import kotlin.LazyKt;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * JetBrains Focus moves between the light and the smart mode without a restart, and the plugin {@code org.jetbrains.plugins.vue} then
 * overrides the open default of {@link VuePsiResolveSupport}. A caller can keep the default from the light mode. A proxy forwards that
 * default to the override. The checks make sure that the service is in {@code proxied-services.list} and that the generator can make a
 * proxy for it.
 * <p>
 * The test is in Java, because the proxy generator is Kotlin {@code internal}.
 */
@TestApplication
@SuppressWarnings("KotlinInternalInJava")
public class VueBasicPluginProxiedServicesTest {
  private static final Class<VuePsiResolveSupport> KEY = VuePsiResolveSupport.class;

  @Test
  public void theOverriddenDefaultOfTheBasicModuleIsListed() {
    assertThat(ContainerUtilKt.getProxiedServicesList()).contains(KEY.getName());
  }

  @Test
  public void theListedServiceIsProxied() throws ReflectiveOperationException {
    // the default is a Kotlin internal class
    var constructor = Class.forName("org.jetbrains.vuejs.lang.VueDefaultPsiResolveSupport").getDeclaredConstructor();
    constructor.setAccessible(true);
    VuePsiResolveSupport proxy = proxyOf(constructor.newInstance());
    assertThat(proxy).isInstanceOf(com.intellij.serviceContainer.ServiceProxyInstrumentation.class);
    assertThat(proxy.getClass().getName()).startsWith(KEY.getName() + "$Proxy");
  }

  @Test
  public void aProxyForwardsAndResets() {
    Pair<String, String> light = Pair.create("{{", "}}");
    Pair<String, String> smart = Pair.create("[[", "]]");
    VuePsiResolveSupport proxy = proxyOf(supportWithDelimiters(light));
    assertEquals(light, delimitersOf(proxy));

    setForwarding(proxy, supportWithDelimiters(smart));
    assertEquals(smart, delimitersOf(proxy));

    setForwarding(proxy, null);
    assertEquals(light, delimitersOf(proxy));
  }

  /** Creates a support that gives {@code delimiters}. The test calls no other method of it. */
  private static @NotNull VuePsiResolveSupport supportWithDelimiters(@NotNull Pair<String, String> delimiters) {
    return (VuePsiResolveSupport)Proxy.newProxyInstance(KEY.getClassLoader(), new Class<?>[]{KEY}, (self, method, args) -> delimiters);
  }

  private static @Nullable Pair<String, String> delimitersOf(@NotNull VuePsiResolveSupport support) {
    return support.getInterpolationDelimiters(PsiUtilCore.NULL_PSI_ELEMENT);
  }

  private static @NotNull VuePsiResolveSupport proxyOf(@NotNull Object delegate) {
    return com.intellij.serviceContainer.ServiceProxyGenerator.INSTANCE.createInstance(KEY, delegate);
  }

  /** Makes the proxy forward to {@code target}, or to its own delegate again for {@code null}, as the container does on a move. */
  private static void setForwarding(@NotNull Object proxy, @Nullable Object target) {
    var instrumentation = (com.intellij.serviceContainer.ServiceProxyInstrumentation)proxy;
    instrumentation.setForwarding(target == null ? null : LazyKt.lazyOf(target));
  }
}
