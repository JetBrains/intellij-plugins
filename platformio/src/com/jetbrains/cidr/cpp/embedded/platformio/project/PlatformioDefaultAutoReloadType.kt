package com.jetbrains.cidr.cpp.embedded.platformio.project

import com.intellij.openapi.externalSystem.autoimport.ExternalSystemProjectTrackerSettings.AutoReloadType
import com.intellij.openapi.externalSystem.autoimport.ExternalSystemProjectTrackerSettings.DefaultAutoReloadType
import com.intellij.openapi.externalSystem.model.ProjectSystemId

internal class PlatformioDefaultAutoReloadType : DefaultAutoReloadType {
  override val systemId: ProjectSystemId get() = ID

  override val autoReloadType: AutoReloadType get() = AutoReloadType.SELECTIVE
}
