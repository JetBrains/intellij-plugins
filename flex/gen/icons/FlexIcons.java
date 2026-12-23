package icons;

import com.intellij.ui.IconManager;
import org.jetbrains.annotations.NotNull;

import javax.swing.*;

/**
 * NOTE THIS FILE IS AUTO-GENERATED
 * DO NOT EDIT IT BY HAND, run "Generate icon classes" configuration instead
 */
public final class FlexIcons {
  private static @NotNull Icon load(@NotNull String path, int cacheKey, int flags) {
    return IconManager.getInstance().loadRasterizedIcon(path, FlexIcons.class.getClassLoader(), cacheKey, flags);
  }
  private static @NotNull Icon load(@NotNull String expUIPath, int expUICacheKey, int expUIFlags, @NotNull String path, int cacheKey, int flags) {
    return IconManager.getInstance().loadRasterizedIcon(path, expUIPath, FlexIcons.class.getClassLoader(), cacheKey, flags, expUICacheKey, expUIFlags);
  }

  public static final class Classes {
    /** 16x16 */ public static final @NotNull Icon ActionScriptClass = load("images/expui/classes/actionScriptClass.svg", -584357949, 66, "images/classes/ActionScriptClass.svg", -308737154, 64);
    /** 16x16 */ public static final @NotNull Icon ActionScriptInterface = load("images/expui/classes/actionScriptInterface.svg", 1352852152, 66, "images/classes/ActionScriptInterface.svg", 1121660723, 65);
    /** 16x16 */ public static final @NotNull Icon XmlBackedClass = load("images/expui/classes/xmlBackedClass.svg", -738169690, 66, "images/classes/XmlBackedClass.svg", -722770253, 64);
  }

  /** 16x16 */ public static final @NotNull Icon Flash_remote_debug = load("images/flash_remote_debug.svg", 1838364291, 64);
  /** 16x16 */ public static final @NotNull Icon Flash_run_config = load("images/flash_run_config.svg", -185729959, 64);

  public static final class Flex {
    /** 16x16 */ public static final @NotNull Icon Flash_builder = load("images/flex/flash_builder.svg", 913161402, 64);
    /** 16x16 */ public static final @NotNull Icon Flash_module_closed = load("images/flex/flash_module_closed.svg", 211531465, 66);
    /** 16x16 */ public static final @NotNull Icon Flexunit = load("images/flex/flexunit.svg", -1307029887, 64);

    public static final class Sdk {
      /** 16x16 */ public static final @NotNull Icon Flex_sdk = load("images/flex/sdk/flex_sdk.svg", 466154479, 64);
      /** 16x16 */ public static final @NotNull Icon MavenFlex = load("images/expui/build/mavenFlex.svg", -1577520655, 66, "images/flex/sdk/mavenFlex.svg", -1550864337, 64);
    }
  }
}
