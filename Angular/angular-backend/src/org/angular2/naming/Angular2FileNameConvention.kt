// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.naming

import com.intellij.lang.javascript.names.JSNameSuggestionsUtil
import com.intellij.lang.javascript.psi.ecma6.ES6Decorator
import com.intellij.lang.javascript.psi.ecmal4.JSClass
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.util.PsiTreeUtil
import org.angular2.Angular2DecoratorUtil.COMPONENT_DEC
import org.angular2.Angular2DecoratorUtil.DIRECTIVE_DEC
import org.angular2.Angular2DecoratorUtil.MODULE_DEC
import org.angular2.Angular2DecoratorUtil.PIPE_DEC
import org.angular2.cli.config.AngularConfigProvider
import org.angular2.lang.Angular2LangUtil
import org.angular2.lang.Angular2LangUtil.AngularVersion

/**
 * The kind of an Angular class, which the Angular CLI generates with the schematic of [schematic].
 *
 * The CLI names the file of the class `<name><separator><type>.ts`, like `user-profile.component.ts`.
 * For a kind with [hasTypeSeparatorOption], the `typeSeparator` option sets the separator, and the type is always [type].
 * For each other kind, the `type` option sets the type, and the separator is always a dot.
 * The CLI puts the file of a kind with [hasOwnFolder] into a new folder, and each other file into the current folder.
 */
internal enum class Angular2EntityKind(
  val decorator: String,
  val type: String,
  val hasTypeSeparatorOption: Boolean,
  val hasOwnFolder: Boolean,
) {
  COMPONENT(COMPONENT_DEC, "component", false, true),
  DIRECTIVE(DIRECTIVE_DEC, "directive", false, false),
  SERVICE("Injectable", "service", false, false),
  MODULE(MODULE_DEC, "module", true, true),
  PIPE(PIPE_DEC, "pipe", true, false);

  val schematic: String get() = "@schematics/angular:$type"

  companion object {
    /**
     * Gives the kind of the first decorator of [jsClass] with the name of a kind.
     * The check uses only the decorator name, so the class can be outside of an Angular project.
     */
    fun of(jsClass: JSClass): Angular2EntityKind? =
      PsiTreeUtil.getChildrenOfType(jsClass.attributeList, ES6Decorator::class.java)
        ?.firstNotNullOfOrNull { decorator -> entries.find { it.decorator == decorator.decoratorName } }
  }
}

/**
 * The file name convention of an Angular class: the type suffix and the separator before it.
 * An empty [type] gives a file name without a suffix, like `user-profile.ts` for `UserProfile`.
 * With [camelCaseName], the name part is in camel case, like `dateFormat.pipe.ts` for `DateFormatPipe`.
 * With [isCustomType], the [type] is not the type of the Angular kind, like `page` of `home.page.ts`,
 * and a class name without the type gives a file name without the type.
 *
 * Angular CLI 20 and later generates a component, a directive and a service without a type suffix,
 * and puts a hyphen before the type of a module and a pipe: `user-profile.ts`, `date-format-pipe.ts`.
 * An older CLI puts a dot before the type of each kind: `user-profile.component.ts`, `date-format.pipe.ts`.
 * The `previous-style-guide` migration of Angular 20 keeps the old convention in `angular.json`.
 */
internal data class Angular2FileNameConvention(
  val type: String,
  val separator: String,
  val camelCaseName: Boolean = false,
  val isCustomType: Boolean = false,
) {

  /**
   * Gives the file name without the extension for a class with [className].
   * A class name that ends with the type gives the file name without the type in the name part.
   */
  fun fileName(className: String): String {
    val typeInClassName = classify(type)
    val hasType = className.endsWith(typeInClassName, ignoreCase = true)
    if (type.isEmpty() || isCustomType && !hasType) return namePart(className)
    val name = if (hasType) className.dropLast(typeInClassName.length) else className
    val namePart = namePart(name)
    return if (namePart.isEmpty()) type else "$namePart$separator$type"
  }

  private fun namePart(name: String): String =
    if (camelCaseName) name.replaceFirstChar { it.lowercaseChar() } else dasherize(name)

  companion object {
    private val NO_SUFFIX = Angular2FileNameConvention("", ".")

    private val DASHED_NAME = Regex("[a-z\\d]+(?:-[a-z\\d]+)*")
    private val CAMEL_CASE_NAME = Regex("[a-z][a-zA-Z\\d]*")
    private val NAME_WITH_TYPE = Regex("(.+)\\.([a-z][a-z\\d-]*)")
    private val DECAMELIZE = Regex("([a-z\\d])([A-Z])")
    private val CAMELIZE = Regex("[-_. ]+(\\w)")

    /**
     * Gives the convention for a new file name of [jsClass].
     *
     * The current file name wins when it matches the class name, because the user keeps one convention in a project.
     * For another file name, the convention comes from the `schematics` of `angular.json`, then from the Angular version.
     * A camel case name before the type stays, like `dateFormat.pipe.ts`, because an old pipe file has the name of the pipe.
     * Gives `null` when the file name matches the class name in a case style that Angular does not use, like `UserProfile.ts`.
     * The JavaScript code style then selects the file name.
     */
    fun of(jsClass: JSClass, kind: Angular2EntityKind): Angular2FileNameConvention? {
      val className = jsClass.name ?: return null
      val virtualFile = jsClass.containingFile?.virtualFile ?: return null
      return if (JSNameSuggestionsUtil.matchesFileNameRelaxed(jsClass))
        ofFileName(virtualFile.nameWithoutExtension, className, kind)
      else
        ofProject(jsClass, virtualFile, kind)
    }

    private fun ofFileName(fileName: String, className: String, kind: Angular2EntityKind): Angular2FileNameConvention? {
      NAME_WITH_TYPE.matchEntire(fileName)?.let { match ->
        val type = match.groupValues[2]
        val name = match.groupValues[1]
        if (className.endsWith(classify(type), ignoreCase = true)) {
          val isCustomType = type != kind.type
          return when {
            DASHED_NAME.matches(name) -> Angular2FileNameConvention(type, ".", isCustomType = isCustomType)
            CAMEL_CASE_NAME.matches(name) -> Angular2FileNameConvention(type, ".", camelCaseName = true, isCustomType = isCustomType)
            else -> null
          }
        }
      }
      return if (DASHED_NAME.matches(fileName)) NO_SUFFIX else null
    }

    private fun ofProject(jsClass: JSClass, virtualFile: VirtualFile, kind: Angular2EntityKind): Angular2FileNameConvention {
      val options = AngularConfigProvider.findAngularProject(jsClass.project, virtualFile)?.getSchematicOptions(kind.schematic)
      val newStyleGuide = Angular2LangUtil.isAtLeastAngularVersion(jsClass, AngularVersion.V_20)
      return if (kind.hasTypeSeparatorOption) {
        val separator = options?.typeSeparator?.takeIf { it == "." || it == "-" } ?: if (newStyleGuide) "-" else "."
        Angular2FileNameConvention(kind.type, separator)
      }
      else {
        val type = options?.type ?: if (newStyleGuide) "" else kind.type
        Angular2FileNameConvention(dasherize(type), ".")
      }
    }

    /**
     * Gives the new name of the folder of a class file, when the folder has the name of the class file without its type.
     * The Angular CLI puts a component or a module into such a folder, like `user-profile/user-profile.component.ts`
     * or `shared/shared-module.ts`.
     * Gives `null` for a folder with another name, and for a kind without [Angular2EntityKind.hasOwnFolder].
     * The new folder name has no type, also when the new file name gets a type, like `filter-menu.component`.
     *
     * @param oldFileName the old name of the class file, without the extension
     * @param newFileName the new name of the class file, without the extension
     */
    fun newFolderName(folderName: String, oldFileName: String, newFileName: String, kind: Angular2EntityKind): String? {
      if (!kind.hasOwnFolder) return null
      if (oldFileName == folderName) {
        return NAME_WITH_TYPE.matchEntire(newFileName)?.groupValues?.get(1) ?: newFileName.removeSuffix("-${kind.type}").ifEmpty { null }
      }
      val typeSuffix = oldFileName.removePrefix(folderName).takeIf { it != oldFileName } ?: return null
      if (typeSuffix != "-${kind.type}" && !TYPE_SUFFIX.matches(typeSuffix)) return null
      return newFileName.removeSuffix(typeSuffix).takeIf { it.isNotEmpty() }
    }

    private val TYPE_SUFFIX = Regex("\\.[a-z][a-z\\d-]*")

    /**
     * Gives the type of a file name with a dot before the type, as a part of a class name: `home.page` gives `Page`.
     *
     * @param fileName the name of the class file, without the extension
     */
    fun classTypeOfFileName(fileName: String): String? =
      NAME_WITH_TYPE.matchEntire(fileName)?.let { classify(it.groupValues[2]) }

    /** The `dasherize` function of the Angular CLI: `UserProfile` gives `user-profile`. */
    fun dasherize(name: String): String =
      name.replace(DECAMELIZE, "$1_$2").lowercase().replace('_', '-').replace(' ', '-')

    /** The `classify` function of the Angular CLI: `user-profile` gives `UserProfile`. */
    private fun classify(name: String): String =
      name.replace(CAMELIZE) { it.groupValues[1].uppercase() }.replaceFirstChar { it.uppercaseChar() }
  }
}
