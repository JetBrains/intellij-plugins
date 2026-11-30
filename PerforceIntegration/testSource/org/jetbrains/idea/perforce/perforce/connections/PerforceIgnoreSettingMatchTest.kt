package org.jetbrains.idea.perforce.perforce.connections

import com.intellij.openapi.util.SystemInfo
import org.jetbrains.idea.perforce.perforce.connections.PerforceP4ConfigVirtualFileListener.matchesIgnoreSetting
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PerforceIgnoreSettingMatchTest {
  private val root = if (SystemInfo.isWindows) "C:/ws" else "/ws"

  @Test
  fun `a bare name matches the file in any directory`() {
    assertTrue(matches(".p4ignore", "$root/.p4ignore"))
    assertTrue(matches(".p4ignore", "$root/Source/.p4ignore"))
    assertFalse(matches(".p4ignore", "$root/other.txt"))
  }

  @Test
  fun `entries are separated by a semicolon`() {
    assertTrue(matches(".p4ignore;named.txt", "$root/named.txt"))
    assertTrue(matches(".p4ignore;named.txt", "$root/.p4ignore"))
    assertFalse(matches(".p4ignore;named.txt", "$root/other.txt"))
  }

  @Test
  fun `a relative path matches the full suffix`() {
    assertTrue(matches("rules/custom.txt;named.txt", "$root/rules/custom.txt"))
    assertTrue(matches("./rules/custom.txt", "$root/Game/rules/custom.txt"))
    assertFalse(matches("rules/custom.txt", "$root/custom.txt"))
    assertFalse(matches("rules/custom.txt", "$root/myrules/custom.txt"))
  }

  @Test
  fun `an absolute path matches only that file`() {
    assertTrue(matches("$root/.p4ignore", "$root/.p4ignore"))
    assertTrue(matches("$root/rules/../.p4ignore", "$root/.p4ignore"))
    assertFalse(matches("$root/.p4ignore", "$root/Source/.p4ignore"))
  }

  @Test
  fun `an absolute path in a list`() {
    val other = if (SystemInfo.isWindows) "C:/etc/.systemp4ignore" else "/etc/.systemp4ignore"
    assertTrue(matches(".p4ignore;$other", other))
  }

  @Test
  fun `a drive letter keeps its colon`() {
    if (!SystemInfo.isWindows) return
    assertTrue(matches("C:/ws/.p4ignore", "C:/ws/.p4ignore"))
    assertTrue(matches("C:/ws/.p4ignore;named.txt", "$root/named.txt"))
  }

  @Test
  fun `a space in an entry is part of the file name`() {
    assertTrue(matches(" leading.txt", "$root/ leading.txt"))
    assertFalse(matches(" leading.txt", "$root/leading.txt"))
  }

  @Test
  fun `dots in a relative entry are resolved before matching`() {
    assertTrue(matches("rules/../named.txt", "$root/named.txt"))
    assertTrue(matches("rules/../named.txt", "$root/Game/named.txt"))
    assertTrue(matches("rules/../named.txt", "$root/rules/named.txt"))
    assertTrue(matches("../rules/named.txt", "$root/rules/named.txt"))
  }

  @Test
  fun `no setting matches nothing`() {
    assertFalse(matches(null, "$root/.p4ignore"))
  }

  private fun matches(setting: String?, path: String): Boolean = matchesIgnoreSetting(setting, path.substringAfterLast('/'), path)
}
