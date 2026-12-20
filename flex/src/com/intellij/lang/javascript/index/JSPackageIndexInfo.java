package com.intellij.lang.javascript.index;

import org.jetbrains.annotations.NotNull;

public final class JSPackageIndexInfo {
  public final @NotNull String name;
  public final Kind kind;
  public final boolean isPublic;

  public JSPackageIndexInfo(@NotNull String name, @NotNull Kind kind, boolean isPublic) {
    this.kind = kind;
    this.name = name;
    this.isPublic = isPublic;
  }

  public boolean isEquivalentTo(@NotNull String el, @NotNull Kind currentKind, boolean currentPublic) {
    return kind == currentKind && isPublic == currentPublic && name.equals(el);
  }

  public enum Kind {
    PACKAGE, CLASS, INTERFACE, VARIABLE, FUNCTION  // do not exceed 16 ordinals
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;

    JSPackageIndexInfo that = (JSPackageIndexInfo)o;

    if (isPublic != that.isPublic) return false;
    if (kind != that.kind) return false;
    if (!name.equals(that.name)) return false;

    return true;
  }

  @Override
  public int hashCode() {
    int result = name.hashCode();
    result = 31 * result + kind.hashCode();
    result = 31 * result + (isPublic ? 1 : 0);
    return result;
  }
}