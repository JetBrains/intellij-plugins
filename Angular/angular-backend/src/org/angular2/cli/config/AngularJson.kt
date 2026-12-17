// Copyright 2000-2019 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.angular2.cli.config

import com.fasterxml.jackson.annotation.JsonAlias
import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.core.JsonParser
import com.fasterxml.jackson.core.JsonToken
import com.fasterxml.jackson.databind.DeserializationContext
import com.fasterxml.jackson.databind.JsonDeserializer
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.annotation.JsonDeserialize
import java.io.IOException

class AngularJson {
  @JsonProperty("projects")
  val projects: Map<String, AngularJsonProject> = HashMap()

  @JsonProperty("defaultProject")
  val defaultProject: String? = null

  @JsonProperty("apps")
  val legacyApps: List<AngularJsonLegacyApp> = ArrayList()

  @JsonProperty("project")
  val legacyProject: AngularJsonLegacyProject? = null

  @JsonProperty("e2e")
  val legacyE2E: AngularJsonLegacyE2E? = null

  @JsonProperty("test")
  val legacyTest: AngularJsonLegacyTest? = null

  @JsonProperty("lint")
  val legacyLint: List<AngularJsonLintOptions> = ArrayList()

  @JsonProperty("schematics")
  @JsonDeserialize(using = SchematicsDeserializer::class)
  val schematics: Map<String, AngularJsonSchematicOptions> = emptyMap()
}

class AngularJsonProject {
  @JsonProperty("projectType")
  val projectType: AngularProject.AngularProjectType? = null

  @JsonProperty("name")
  val name: String? = null

  @JsonProperty("root")
  val rootPath: String? = null

  @JsonProperty("sourceRoot")
  val sourceRoot: String? = null

  @JsonProperty("targets")
  @JsonAlias(value = ["architect"])
  val targets: AngularJsonTargets? = null

  @JsonProperty("schematics")
  @JsonDeserialize(using = SchematicsDeserializer::class)
  val schematics: Map<String, AngularJsonSchematicOptions> = emptyMap()
}

/**
 * The defaults of one schematic in the `schematics` of `angular.json`, like `@schematics/angular:component`.
 * The model keeps only the options that select the name of a generated file.
 */
class AngularJsonSchematicOptions(val type: String?, val typeSeparator: String?)

class AngularJsonTargets {
  @JsonProperty("build")
  val build: AngularJsonBuild? = null

  @JsonProperty("test")
  val test: AngularJsonTest? = null

  @JsonProperty("e2e")
  val e2e: AngularJsonE2E? = null

  @JsonProperty("lint")
  val lint: AngularJsonLint? = null
}

class AngularJsonE2E {
  @JsonProperty("options")
  val options: AngularJsonE2EOptions? = null
}

class AngularJsonE2EOptions {
  @JsonProperty("protractorConfig")
  val protractorConfig: String? = null
}

class AngularJsonTest {
  @JsonProperty("options")
  val options: AngularJsonTestOptions? = null
}

class AngularJsonTestOptions {
  @JsonProperty("karmaConfig")
  val karmaConfig: String? = null

  @JsonProperty("inlineStyleLanguage")
  val inlineStyleLanguage: String? = null
}

class AngularJsonBuild {
  @JsonProperty("options")
  val options: AngularJsonBuildOptions? = null

  @JsonProperty("configurations")
  val configurations: Map<String, AngularJsonBuildConfiguration> = HashMap()
}

class AngularJsonBuildConfiguration {
  @JsonProperty("assets")
  @JsonDeserialize(using = AssetPatternsDeserializer::class)
  val assets: List<AngularJsonAssetPattern>? = null
}

open class AngularJsonBuildOptionsBase {
  @JsonProperty("stylePreprocessorOptions")
  val stylePreprocessorOptions: AngularJsonStylePreprocessorOptions? = null

  @JsonProperty("index")
  @JsonDeserialize(using = IndexPropertyDeserializer::class)
  val index: String? = null

  @JsonProperty("tsConfig")
  @JsonAlias("tsconfig")
  val tsConfig: String? = null

  @JsonProperty("inlineStyleLanguage")
  val inlineStyleLanguage: String? = null

  @JsonProperty("styles")
  @JsonDeserialize(using = StringOrObjectWithInputDeserializer::class)
  val styles: List<String>? = null

  @JsonProperty("assets")
  @JsonDeserialize(using = AssetPatternsDeserializer::class)
  val assets: List<AngularJsonAssetPattern>? = null
}

/**
 * An entry of the `assets` build option. The entry is a path string or an object with a glob.
 */
sealed interface AngularJsonAssetPattern

class AngularJsonAssetPath(val path: String) : AngularJsonAssetPattern

class AngularJsonAssetGlob : AngularJsonAssetPattern {
  @JsonProperty("glob")
  val glob: String? = null

  @JsonProperty("input")
  val input: String? = null

  @JsonProperty("output")
  val output: String? = null

  @JsonProperty("ignore")
  @JsonDeserialize(using = StringOrStringArrayDeserializer::class)
  val ignore: List<String> = emptyList()
}

class AngularJsonBuildOptions : AngularJsonBuildOptionsBase()

class AngularJsonStylePreprocessorOptions {
  @JsonProperty("includePaths")
  val includePaths: List<String> = ArrayList()
}

class AngularJsonLint {
  @JsonProperty("options")
  val options: AngularJsonLintOptions? = null

  @JsonProperty("configurations")
  val configurations: Map<String, AngularJsonLintOptions> = HashMap()
}

class AngularJsonLintOptions {
  @JsonProperty("tsConfig")
  @JsonAlias("project")
  @JsonDeserialize(using = StringOrStringArrayDeserializer::class)
  val tsConfig: List<String> = emptyList()

  @JsonProperty("tslintConfig")
  val tsLintConfig: String? = null

  @JsonProperty("files")
  @JsonDeserialize(using = StringOrStringArrayDeserializer::class)
  val files: List<String> = emptyList()

  @JsonProperty("exclude")
  @JsonDeserialize(using = StringOrStringArrayDeserializer::class)
  val exclude: List<String> = emptyList()
}

class AngularJsonLegacyApp : AngularJsonBuildOptionsBase() {
  @JsonProperty("appRoot")
  val appRoot: String? = null

  @JsonProperty("root")
  val root: String? = null

  @JsonProperty("name")
  val name: String? = null
}

class AngularJsonLegacyProject {
  @JsonProperty("name")
  val name: String? = null
}

class AngularJsonLegacyE2E {
  val protractor: AngularJsonLegacyConfig? = null
}

class AngularJsonLegacyTest {
  val karma: AngularJsonLegacyConfig? = null
}

class AngularJsonLegacyConfig {
  val config: String? = null
}

private class StringOrObjectWithInputDeserializer : JsonDeserializer<List<String>>() {
  @Throws(IOException::class)
  override fun deserialize(jsonParser: JsonParser, deserializationContext: DeserializationContext): List<String> {
    val files = mutableListOf<String>()
    if (jsonParser.currentToken() === JsonToken.START_ARRAY) {
      while (jsonParser.nextToken() !== JsonToken.END_ARRAY) {
        when (jsonParser.currentToken()) {
          JsonToken.START_OBJECT -> while (jsonParser.nextToken() !== JsonToken.END_OBJECT) {
            assert(jsonParser.currentToken() === JsonToken.FIELD_NAME)
            val propName = jsonParser.currentName()
            jsonParser.nextToken()
            if (propName == "input") {
              files.add(jsonParser.valueAsString)
            }
            else {
              jsonParser.skipChildren()
            }
          }
          JsonToken.VALUE_STRING -> files.add(jsonParser.valueAsString)
          else -> deserializationContext.handleUnexpectedToken(String::class.java, jsonParser)
        }
      }
    }
    else {
      deserializationContext.handleUnexpectedToken(List::class.java, jsonParser)
    }
    return files
  }
}

private class AssetPatternsDeserializer : JsonDeserializer<List<AngularJsonAssetPattern>>() {
  override fun deserialize(jsonParser: JsonParser, deserializationContext: DeserializationContext): List<AngularJsonAssetPattern> {
    if (jsonParser.currentToken() !== JsonToken.START_ARRAY) {
      jsonParser.skipChildren()
      return emptyList()
    }
    val patterns = mutableListOf<AngularJsonAssetPattern>()
    while (jsonParser.nextToken() !== JsonToken.END_ARRAY) {
      when (jsonParser.currentToken()) {
        JsonToken.VALUE_STRING -> patterns.add(AngularJsonAssetPath(jsonParser.valueAsString))
        JsonToken.START_OBJECT -> patterns.add(deserializationContext.readValue(jsonParser, AngularJsonAssetGlob::class.java))
        else -> jsonParser.skipChildren()
      }
    }
    return patterns
  }
}

private class StringOrStringArrayDeserializer : JsonDeserializer<List<String>>() {
  override fun deserialize(jsonParser: JsonParser, deserializationContext: DeserializationContext): List<String> {
    val items = mutableListOf<String>()
    when (jsonParser.currentToken()) {
      JsonToken.START_ARRAY ->
        while (jsonParser.nextToken() !== JsonToken.END_ARRAY) {
          if (jsonParser.currentToken() === JsonToken.VALUE_STRING) {
            items.add(jsonParser.valueAsString)
          }
          else {
            deserializationContext.handleUnexpectedToken(String::class.java, jsonParser)
          }
        }
      JsonToken.VALUE_STRING -> items.add(jsonParser.valueAsString)
      else -> deserializationContext.handleUnexpectedToken(String::class.java, jsonParser)
    }
    return items
  }
}

/**
 * Reads the `schematics` object of `angular.json` with the schematic names as keys, like `@schematics/angular:component`.
 * The deserializer skips a value of an unexpected type, and reads `null` as no schematics,
 * so a wrong option does not stop the read of the file.
 */
private class SchematicsDeserializer : JsonDeserializer<Map<String, AngularJsonSchematicOptions>>() {
  override fun deserialize(jsonParser: JsonParser, deserializationContext: DeserializationContext): Map<String, AngularJsonSchematicOptions> {
    val node = jsonParser.readValueAsTree<JsonNode>()
    if (node == null || !node.isObject) return emptyMap()
    return node.properties()
      .filter { (_, options) -> options.isObject }
      .associate { (name, options) ->
        name to AngularJsonSchematicOptions(options.stringValue("type"), options.stringValue("typeSeparator"))
      }
  }

  override fun getNullValue(deserializationContext: DeserializationContext): Map<String, AngularJsonSchematicOptions> =
    emptyMap()

  private fun JsonNode.stringValue(name: String): String? =
    get(name)?.takeIf { it.isTextual }?.textValue()
}

private class IndexPropertyDeserializer : JsonDeserializer<String>() {
  @Throws(IOException::class)
  override fun deserialize(jsonParser: JsonParser, deserializationContext: DeserializationContext): String? =
    when (jsonParser.currentToken()) {
      JsonToken.VALUE_STRING -> jsonParser.valueAsString
      JsonToken.START_OBJECT -> {
        var input: String? = null
        while (jsonParser.nextToken() !== JsonToken.END_OBJECT) {
          if (jsonParser.currentToken() === JsonToken.FIELD_NAME) {
            val propName = jsonParser.currentName()
            jsonParser.nextToken()
            if (propName == "input")
              input = jsonParser.valueAsString
          }
        }
        input
      }
      else -> {
        deserializationContext.handleUnexpectedToken(String::class.java, jsonParser)
        null
      }
    }
}