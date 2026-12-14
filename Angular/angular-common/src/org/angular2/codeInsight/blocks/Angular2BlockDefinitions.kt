// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.angular2.codeInsight.blocks

import com.intellij.javascript.web.common.NodePackageVersion
import com.intellij.polySymbols.PolySymbol
import org.angular2.codeInsight.blocks.Angular2BlocksVersion.V_18_1
import org.angular2.codeInsight.blocks.Angular2BlocksVersion.V_19_0
import org.angular2.codeInsight.blocks.Angular2BlocksVersion.V_20_2
import org.angular2.codeInsight.blocks.Angular2BlocksVersion.V_21_2
import org.angular2.codeInsight.blocks.Angular2BlocksVersion.V_22_0
import org.angular2.lang.html.Angular2TemplateSyntax

/**
 * An Angular version that changes the Angular blocks.
 * Each entry starts a version range, and the range ends at the next entry.
 */
internal enum class Angular2BlocksVersion(val major: Int, val minor: Int) {
  V_17_0(17, 0),
  V_18_1(18, 1),
  V_19_0(19, 0),
  V_20_2(20, 2),
  V_21_2(21, 2),
  V_22_0(22, 0);

  companion object {
    /**
     * Gives the version range of the `@angular/core` [version], or `null` if the version has no blocks.
     * A version without a SemVer value counts as 18.1, as in [org.angular2.lang.Angular2LangUtil.getTemplateSyntax].
     */
    fun of(version: NodePackageVersion?): Angular2BlocksVersion? =
      when {
        version == null -> null
        version.semVer == null -> V_18_1
        else -> entries.lastOrNull { version.isAtLeast(it.major, it.minor) }
      }

    /**
     * Gives the newest version range that the template [syntax] supports, or `null` if the syntax has no blocks.
     */
    fun of(syntax: Angular2TemplateSyntax): Angular2BlocksVersion? =
      when (syntax) {
        Angular2TemplateSyntax.V_2, Angular2TemplateSyntax.V_2_NO_EXPANSION_FORMS -> null
        Angular2TemplateSyntax.V_17 -> V_17_0
        Angular2TemplateSyntax.V_18_1 -> V_18_1
        Angular2TemplateSyntax.V_20 -> V_19_0
        Angular2TemplateSyntax.V_22 -> V_22_0
      }
  }
}

/**
 * Builds the static Angular blocks for the version range [version].
 * An `if` with the [version] adds a block, a parameter or a property that only some Angular versions have.
 * A new version that changes the blocks must also be an entry of [Angular2BlocksVersion].
 */
internal fun buildAngular2StaticBlockSymbols(version: Angular2BlocksVersion): List<Angular2HtmlBlockSymbol> = angular2StaticBlocks {
  block("defer") {
    description("angular.block.defer")
    docUrl("https://angular.dev/guide/defer#defer")
    primary()
    parameter("when") {
      description("angular.block.defer.parameter.when")
      docUrl("https://angular.dev/guide/defer#triggers")
    }
    parameter("on") {
      description("angular.block.defer.parameter.on")
      docUrl("https://angular.dev/guide/defer#triggers")
      exclusiveForJs()
      trigger("idle") {
        description("angular.block.defer.parameter.on.trigger.idle")
        docUrl("https://angular.dev/guide/defer#on-idle")
      }
      trigger("viewport") {
        description("angular.block.defer.parameter.on.trigger.viewport")
        docUrl("https://angular.dev/guide/defer#on-viewport")
        parameter("template-reference-variable")
      }
      trigger("interaction") {
        description("angular.block.defer.parameter.on.trigger.interaction")
        docUrl("https://angular.dev/guide/defer#on-interaction")
        parameter("template-reference-variable")
      }
      trigger("hover") {
        description("angular.block.defer.parameter.on.trigger.hover")
        docUrl("https://angular.dev/guide/defer#on-hover")
        parameter("template-reference-variable")
      }
      trigger("immediate") {
        description("angular.block.defer.parameter.on.trigger.immediate")
        docUrl("https://angular.dev/guide/defer#on-immediate")
      }
      trigger("timer") {
        description("angular.block.defer.parameter.on.trigger.timer")
        docUrl("https://angular.dev/guide/defer#on-timer")
        parameter("time-duration", required = true)
      }
    }
    parameterPrefix("prefetch") {
      description("angular.block.defer.prefix.prefetch")
      docUrl("https://angular.dev/guide/defer#prefetching")
    }
    if (version >= V_19_0) {
      parameterPrefix("hydrate") {
        description("angular.block.defer.prefix.hydrate")
        docUrl("https://angular.dev/guide/defer")
        parameter("never") {
          description("angular.block.defer.prefix.hydrate.parameter.never")
          docUrl("https://angular.dev/guide/defer")
          unique()
          noContent()
        }
        parameter("when") {
          description("angular.block.defer.prefix.hydrate.parameter.when")
          docUrl("https://angular.dev/guide/defer")
        }
      }
    }
  }

  block("placeholder") {
    description("angular.block.placeholder")
    docUrl("https://angular.dev/guide/defer#placeholder")
    primaryBlock("defer")
    unique()
    parameter("minimum") {
      description("angular.block.placeholder.parameter.minimum")
      docUrl("https://angular.dev/guide/defer#loading")
      unique()
    }
  }

  block("loading") {
    description("angular.block.loading")
    docUrl("https://angular.dev/guide/defer#loading")
    primaryBlock("defer")
    unique()
    parameter("minimum") {
      description("angular.block.loading.parameter.minimum")
      docUrl("https://angular.dev/guide/defer#loading")
      unique()
    }
    parameter("after") {
      description("angular.block.loading.parameter.after")
      docUrl("https://angular.dev/guide/defer#loading")
      unique()
    }
  }

  block("error") {
    description("angular.block.error")
    docUrl("https://angular.dev/guide/defer#error")
    primaryBlock("defer")
    unique()
  }

  block("for") {
    description("angular.block.for")
    docUrl("https://angular.dev/guide/templates/control-flow#for-block---repeaters")
    primary()
    exclusiveForJs()
    primaryExpression()
    parameter("let") {
      description("angular.block.for.parameter.let")
      docUrl(FOR_VARIABLES_DOC_URL)
    }
    parameter("track") {
      description("angular.block.for.parameter.track")
      docUrl("https://angular.dev/guide/templates/control-flow#track-for-calculating-difference-of-two-collections")
      required()
      priority(PolySymbol.Priority.HIGHEST)
      unique()
    }
    implicitVariable("\$count", "number") {
      description("angular.block.for.variable.count")
      docUrl(FOR_VARIABLES_DOC_URL)
    }
    implicitVariable("\$index", "number") {
      description("angular.block.for.variable.index")
      docUrl(FOR_VARIABLES_DOC_URL)
    }
    implicitVariable("\$first", "boolean") {
      description("angular.block.for.variable.first")
      docUrl(FOR_VARIABLES_DOC_URL)
    }
    implicitVariable("\$last", "boolean") {
      description("angular.block.for.variable.last")
      docUrl(FOR_VARIABLES_DOC_URL)
    }
    implicitVariable("\$even", "boolean") {
      description("angular.block.for.variable.even")
      docUrl(FOR_VARIABLES_DOC_URL)
    }
    implicitVariable("\$odd", "boolean") {
      description("angular.block.for.variable.odd")
      docUrl(FOR_VARIABLES_DOC_URL)
    }
  }

  block("empty") {
    description("angular.block.empty")
    docUrl("https://angular.dev/guide/templates/control-flow#empty-block")
    primaryBlock("for")
    unique()
  }

  block("if") {
    description("angular.block.if")
    docUrl(IF_DOC_URL)
    primary()
    primaryExpression()
    parameter("as") {
      description("angular.block.if.parameter.as")
      docUrl(IF_AS_DOC_URL)
      unique()
    }
  }

  block("else if") {
    description("angular.block.else-if")
    docUrl(IF_DOC_URL)
    primaryBlock("if")
    primaryExpression()
    if (version >= V_20_2) {
      parameter("as") {
        description("angular.block.else-if.parameter.as")
        docUrl(IF_AS_DOC_URL)
        unique()
      }
    }
  }

  block("else") {
    description("angular.block.else")
    docUrl(IF_DOC_URL)
    primaryBlock("if")
    unique()
    last()
  }

  block("switch") {
    description("angular.block.switch")
    docUrl(SWITCH_DOC_URL)
    primary()
    nestedSecondaryBlocks()
    primaryExpression()
  }

  block("case") {
    description("angular.block.case")
    docUrl(SWITCH_DOC_URL)
    primaryBlock("switch")
    primaryExpression()
  }

  block("default") {
    description("angular.block.default")
    docUrl(SWITCH_DOC_URL)
    primaryBlock("switch")
    unique()
    preferredLast()
  }

  if (version >= V_21_2) {
    block("default never") {
      if (version >= V_22_0) {
        description("angular.block.default-never")
        primaryExpression(required = false)
      }
      else {
        description("angular.block.default-never.v21-2")
      }
      docUrl("https://angular.dev/api/core/@switch#exhaustive-type-checking")
      primaryBlock("switch")
      preferredLast()
    }
  }

  if (version >= V_18_1) {
    block("let") {
      description("angular.block.let")
      docUrl("https://angular.dev/guide/templates/let-template-variables")
      primary()
      primaryExpression(required = false)
    }
  }
}

private const val FOR_VARIABLES_DOC_URL = "https://angular.dev/guide/templates/control-flow#index-and-other-contextual-variables"
private const val IF_DOC_URL = "https://angular.dev/guide/templates/control-flow#if-block-conditionals"
private const val IF_AS_DOC_URL = "https://angular.dev/guide/templates/control-flow#referencing-the-conditional-expressions-result"
private const val SWITCH_DOC_URL = "https://angular.dev/guide/templates/control-flow#switch-block---selection"
