// Copyright 2000-2024 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.intellij.prisma

import com.intellij.icons.AllIcons
import com.intellij.util.PlatformIcons
import javax.swing.Icon

internal object PrismaIcons {

  val PRISMA = icons.PrismaIcons.Prisma

  val PARAMETER: Icon = PlatformIcons.PARAMETER_ICON
  val FIELD: Icon = PlatformIcons.FIELD_ICON
  val ATTRIBUTE: Icon = PlatformIcons.ANNOTATION_TYPE_ICON
  val TYPE = AllIcons.Nodes.Type
  val ENUM: Icon = PlatformIcons.ENUM_ICON
  val FUNCTION: Icon = PlatformIcons.FUNCTION_ICON
  val KEY_VALUE: Icon = AllIcons.Json.Object
  val ALIAS: Icon = AllIcons.Nodes.ObjectTypeAttribute
  val NAMESPACE: Icon = AllIcons.Nodes.Package
  val MIXIN: Icon = AllIcons.Nodes.Interface

}