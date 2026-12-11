# Vue Split Mode Migration Plan

Issue: [WEB-76545](https://youtrack.jetbrains.com/issue/WEB-76545). Earlier steps: WEB-74979 added `intellij.vuejs.backend`; WEB-80635 moved the Vue language core to `intellij.vuejs.common` and added the basic Vue plugin. The Angular plan (`contrib/Angular/angular-plugin/REMOTE_DEV_MIGRATION.md`) is the model.

## Target

- Kind: plugin
- Plugin id or platform module: `org.jetbrains.plugins.vue` (root module `intellij.vuejs.plugin`) and `org.jetbrains.plugins.vue.basic` (root module `intellij.vuejs.basic.plugin`)
- Plan root: `contrib/vuejs/vuejs-plugin`
- Root descriptor or owning module: `contrib/vuejs/vuejs-plugin/resources/META-INF/plugin.xml`, `contrib/vuejs/vuejs-basic-plugin/resources/META-INF/plugin.xml`
- Last verified: 2026-12-11, `master-dis` on `af2b136cc0227`

## Current Split State

- Loading mode: partially split.
  - The basic plugin holds `intellij.vuejs.common` (embedded). The split-mode frontend product and JetBrains Light bundle the basic plugin.
  - The full plugin depends on the basic plugin. It holds `intellij.vuejs.free`, `intellij.vuejs.backend` and the integration modules. The frontend product does not bundle it.
- Architecture generation: v2.
- Root descriptor state: both root descriptors hold only metadata, plugin dependencies, content and `dependencySupport`.
- Content modules: basic plugin `intellij.vuejs.common`. Full plugin `intellij.vuejs.free`, `intellij.vuejs.backend`, `intellij.vuejs.prettier`, `intellij.vuejs.copyright`, `intellij.vuejs.debugger`, `intellij.vuejs.markdown`, `intellij.vuejs.eslint`, `intellij.vuejs.webpack`.
- Split modules: none. `remote-dev/cwm-guest/plugins/vuejs-frontend` holds an `intellij.vuejs.frontend.split` module with an empty descriptor. No `.idea/modules.xml` entry and no plugin content names it.
- Evidence: `remote-dev/cwm-guest/resources/META-INF/intellij.platform.frontend.split/product-modules.xml`; `JetBrainsLightBasicPluginExtensionsTest`; `VueBasicPluginProxiedServicesTest`.

## Refactoring Overview

- Goal: in split mode, the frontend parses and highlights `.vue` files with the same PSI as the backend, and runs the typing, comment, selection and folding behavior locally. Resolve, indexes, inspections, completion and the TypeScript service stay on the backend.
- Target architecture: as for Angular, the frontend product bundles the full Vue plugin, and the basic plugin stays its dependency.
  - Editor behavior without a model or PostCSS dependency goes to `intellij.vuejs.common`, so JetBrains Light gets it too.
  - The Vue parts that need PostCSS (the `<style>` language and the commenter) go to a new shared content module `intellij.vuejs.postcss` of the full plugin.
  - The rdclient action customizations go to `intellij.vuejs.frontend.split`, a content module of the full plugin.
  - The PostCSS plugin gets a split of its own, tracked in [WEB-80998](https://youtrack.jetbrains.com/issue/WEB-80998): the language core moves to a new shared content module `intellij.postcss.common`, and the frontend product bundles the PostCSS plugin. `intellij.postcss.paid` keeps the rest and loads only on the backend.
- Language selection: `.vue` files have their own file type. An HTML file in a Vue context gets the Vue language from `WebFrameworkHtmlLanguageSubstitutor` on the backend, and `FrontendLanguageSubstitutor` gives it to the frontend.
- PolyContext: the Vue model reads it on the backend only (`VueFileContextProvider`, `VueContext.kt`). The Vue common code does not read it. The generic `PolyContextCustomDataSynchronizer` (WEB-80007) covers the frontend. No Vue work.
- Scope boundaries: no RPC. No frontend resolve. No basic PostCSS plugin for JetBrains Light.
- Planned milestone checklist:
  - [ ] V5. `intellij.vuejs.frontend.split` with the rdclient customizers for the comment, selection, brace and move actions in Vue files. Evidence: Bazel build, the packaging test.
  - [ ] V6. Manual split-mode check with the testing checklist of the language split guide.
- Current milestone: V5.
- Finished milestones:
  - [x] P1. The PostCSS language core (language, file type, lexer, parser, PSI, stub element types, highlighter, color page, formatter, code style, commenter) is in `intellij.postcss.common`. The stub index keys moved to `PostCssStubIndexKeys`. `PostCssFileElementType` reads the CSS stub version from the `languageStubDefinition` of CSS, which only the backend registers. Evidence: Bazel build of PostCSS and its consumers, 297 PostCSS tests, the packaging test.
  - [x] P2. The split-mode frontend product bundles the PostCSS plugin. The DataGrip and JetBrains Light frontends exclude it, as they exclude the CSS plugin. Evidence: the packaging test, `ProductModulesXmlConsistencyTest`.
  - [x] V1. The split-mode frontend product bundles the full Vue plugin. `intellij.vuejs.free` loads there; `intellij.vuejs.backend` and the integration modules do not. The DataGrip and JetBrains Light frontends exclude the full plugin. Evidence: the packaging test, `ProductModulesXmlConsistencyTest`.
  - [x] V2. `VueI18nEmbeddedContentSupport` is in `intellij.vuejs.common`, so the frontend lexes an `<i18n>` tag without attributes as raw text, as the backend does. Evidence: the new `testI18nTag` of the lexer tests, the i18n tests.
  - [x] V3. The new shared module `intellij.vuejs.postcss` of the full plugin holds `VuePostCssStyleLanguageSupport` (before `VueBackendStyleLanguageSupport`) and `VueCommenterProvider`. The frontend gives PostCSS to a `<style>` tag without a known `lang`, as the backend does, and comments `.vue` files locally. `intellij.vuejs.backend` no longer depends on PostCSS. Evidence: the Vue commenter, lexer, parser and proxied services tests; the packaging test.
  - [x] V4. `VueEmbeddedCssProvider` and an `XmlFoldingBuilder` registration for `Vue` are in `intellij.vuejs.common`. The frontend and JetBrains Light run the CSS editor behavior of `.vue` files and fold their tags. The `Vue` registration gives the backend the same builder as before, because `LanguageFolding` used the HTML builder only while `Vue` had none. Evidence: the new `VueFoldingTest`, the Vue typing and CSS tests, `JetBrainsLightBasicPluginExtensionsTest` without the folding exclusion.
- Ordering notes: PostCSS first, because the `<style>` PSI of the frontend can equal the backend PSI only when the frontend parses PostCSS. Then the product layout, then lexer parity, then the editor behavior.

## Current In-Progress Task

- Status: in-progress
- Active feature slice or milestone: V5
- Current worker: language-plugin
- Objective: run the comment, selection, brace and move actions of `.vue` files on the frontend.
- Files, descriptors, modules, or entry points in scope: `remote-dev/cwm-guest/plugins/vuejs-frontend`, the full Vue plugin descriptor.
- Decisions already made: see the decisions below.
- Last completed step: V4.
- Next concrete step: register `intellij.vuejs.frontend.split` as a content module of the full Vue plugin and add the customizers.
- Expected evidence or validation: Bazel build, the packaging test.
- Stop or handoff condition: none.
- Open questions or blockers: none.

### Decisions

- The developer decided to align the layout with Angular: the frontend product bundles the full Vue plugin, and `intellij.vuejs.frontend.split` is a content module of the full plugin.
- The developer decided to split PostCSS in this task, so that the frontend parses a `<style>` tag as the backend does.
- `VuePsiResolveSupport` and `VueStyleLanguageSupport` are open application services in common with defaults; the full plugin overrides them. This exists since WEB-80635.
- Custom interpolation delimiters from the Vue configuration stay on the backend. The frontend uses `{{ }}`. Since WEB-80007.

## Module And Descriptor Inventory

- Module or descriptor: `intellij.vuejs.basic.plugin`
  - Effective kind: shared
  - Runtime role: plugin container of the language core
  - Compile/runtime dependencies: `com.intellij.modules.lang`
  - Evidence: the frontend product and JetBrains Light bundle it
- Module or descriptor: `intellij.vuejs.common`
  - Effective kind: shared
  - Runtime role: languages, file type, lexers, parsers, PSI, highlighters, formatter, rearranger, brace matcher, quote handler, braces typed handler
  - Compile/runtime dependencies: the basic JavaScript and CSS modules, XML, `intellij.javascript.web.common`, platform
  - Evidence: the generated descriptor dependencies; `VueBasicPluginProxiedServicesTest`
- Module or descriptor: `intellij.vuejs.plugin`
  - Effective kind: shared
  - Runtime role: plugin container of the full plugin
  - Compile/runtime dependencies: plugins `JavaScript`, `org.intellij.plugins.postcss`, `org.jetbrains.plugins.vue.basic`
  - Evidence: the root descriptor
- Module or descriptor: `intellij.vuejs.free`
  - Effective kind: shared
  - Runtime role: free tier notification, Vue context web types
  - Evidence: the descriptor dependencies, fixed in WEB-80007
- Module or descriptor: `intellij.vuejs.postcss`
  - Effective kind: shared
  - Runtime role: the PostCSS `<style>` language (`VuePostCssStyleLanguageSupport`) and the Vue commenter
  - Compile/runtime dependencies: `intellij.vuejs.common`, `intellij.postcss.common`, CSS, XML
  - Evidence: plugin-model-tool finds no path to `intellij.platform.backend`; the packaging test
- Module or descriptor: `intellij.vuejs.backend`
  - Effective kind: backend
  - Runtime role: model, resolve, indexes, stubs, inspections, completion, injections, TypeScript service, project wizards
  - Evidence: depends on `intellij.platform.backend` through `intellij.javascript.backend`
- Module or descriptor: `intellij.vuejs.frontend.split` (`remote-dev/cwm-guest/plugins/vuejs-frontend`)
  - Effective kind: not registered
  - Runtime role: none yet; V5 gives it the action customizations
  - Evidence: no `.idea/modules.xml` entry, no plugin content entry

## Feature Inventory

- Feature: language core, formatting and code style
  - Entry points: `fileType`, `lang.parserDefinition`, `lang.syntaxHighlighterFactory`, `html.embeddedContentSupport` (`VueEmbeddedContentSupport`), `metaLanguageProvider`, `tree.CustomLanguageASTComparator`, `lang.braceMatcher`, `quoteHandler`, `lang.formatter`, `fileIndentOptionsProvider`, `lang.rearranger`, `langCodeStyleSettingsProvider`
  - Current owner: `intellij.vuejs.common`
  - State: partial; V1 closes the lexer gap
  - Next worker: language-plugin
  - Evidence: WEB-80635; this inventory
- Feature: `<i18n>` block lexing
  - Entry points: `html.embeddedContentSupport` (`VueI18nEmbeddedContentSupport`)
  - Current owner: `intellij.vuejs.backend`
  - Target owner: `intellij.vuejs.common`
  - State: split-native. Before V2, the frontend lexed the content of an `<i18n>` tag as HTML, and the backend lexed it as raw text.
  - Next worker: language-plugin (V2)
  - Evidence: local inference from `VueI18nEmbeddedContentSupport`, which only checks `lexer is VueLexer`
- Feature: `<style>` language
  - Entry points: `VueStyleLanguageSupport`
  - Current owner: default in common (CSS); override in `intellij.vuejs.backend` (`VueBackendStyleLanguageSupport`, PostCSS)
  - Current owner after V3: the override is in `intellij.vuejs.postcss`
  - State: split-native. Before V3, The backend gives PostCSS to a `<style>` tag without `lang` or with an unknown `lang`; the frontend gives CSS. The PostCSS plugin is backend-only (`intellij.postcss.paid` depends on `intellij.css.backend`), and the frontend product does not bundle it.
  - Next worker: language-plugin (P1, P2, V3)
  - Evidence: `styleLanguageOrPostCss`; the PostCSS descriptor dependencies; the frontend product modules
- Feature: CSS editor behavior in `.vue` files
  - Entry points: `css.embeddedCssProvider` (`VueEmbeddedCssProvider`)
  - Current owner: `intellij.vuejs.backend`
  - Current owner after V4: `intellij.vuejs.common`
  - State: split-native. `CssSupportLoader.isInFileThatSupportsEmbeddedCss` gates `CssTypedHandler`, `CssEnterHandler`, `CssRulesetUpDownMover`, `CssSmartEnterProcessor` and `CssHexColorsFormatPreprocessor`, which run on the frontend.
  - Next worker: code-placement (V4)
  - Evidence: `accio references isInFileThatSupportsEmbeddedCss`
- Feature: folding
  - Entry points: `lang.foldingBuilder`
  - Current owner: none for `Vue`; the HTML `XmlFoldingBuilder` registration in `intellij.xml.analysis.impl` (backend-only) applies through the base language
  - Current owner after V4: `intellij.vuejs.common`, with the class from `intellij.xml.psi.impl`
  - State: split-native
  - Next worker: code-placement (V4)
  - Evidence: `JetBrainsLightBasicPluginExtensionsTest` lists the gap
- Feature: comments
  - Entry points: `multiLangCommenter` (`VueCommenterProvider`)
  - Current owner: `intellij.vuejs.backend`
  - Current owner after V3: `intellij.vuejs.postcss`
  - State: split-native. JetBrains Light, which has only the basic plugin, still has no Vue commenter. The class calls `PostCssCommentProvider` directly, and the basic plugin has no PostCSS dependency.
  - Next worker: code-placement (V3)
  - Evidence: `JetBrainsLightBasicPluginExtensionsTest` lists the gap
- Feature: split-mode action customizations
  - Entry points: `rdclient.editorActionHandlerStrategyCustomizer`, `rdclient.actionCustomization`
  - Current owner: none. The HTML customizers of `intellij.xml.frontend.split` accept only `HtmlFileType`, so they skip `.vue` files.
  - Target owner: `intellij.vuejs.frontend.split`
  - State: not-started
  - Next worker: actions (V5)
  - Evidence: the same gap for Angular templates, found by the manual check of WEB-80007
- Feature: model, resolve, indexes, inspections, completion, injections, TypeScript service, wizards, live templates
  - Entry points: the rest of `intellij.vuejs.backend.xml`
  - Current owner: `intellij.vuejs.backend`
  - State: not-applicable
  - Next worker: none
  - Evidence: the language split guide keeps resolve and indexes on the backend

## Remaining Work

- [x] P1: the PostCSS language core in `intellij.postcss.common`.
- [x] P2: the PostCSS plugin in the frontend product.
- [x] V1: the full Vue plugin in the frontend product.
- [x] V2: `<i18n>` lexing in common.
- [x] V3: `intellij.vuejs.postcss`.
- [x] V4: CSS editor behavior and folding in common.
- [ ] V5: `intellij.vuejs.frontend.split`.
- [ ] V6: manual split-mode check.

## Blockers

- None.

## Validation

- Lint or inspections: the plugin model validation of `plugin-model-tool`.
- Build or tests: not run yet.
- Split-mode proof: not run.
- Refactoring outcome: not-applicable yet.
- Residual risk: `VueInjectionTest#testForbiddenVueContext` fails also on `origin/master` `af2b136cc0227`; it is not part of this work. `VueXmlExtension` (`isSelfClosingTagAllowed`, `isRequiredAttributeImplicitlyPresent`) stays on the backend; check its frontend use in V4. `Angular2EmbeddedCssProvider` has the same CSS editor gap in Angular templates.

## Change Log

- 2026-12-11: inventory and plan. The developer chose the Angular layout and a PostCSS split in this task.
- 2026-12-11: P1 done under WEB-80998.
- 2026-12-11: P2 done under WEB-80998.
- 2026-12-11: V1 done.
- 2026-12-11: V2 done.
- 2026-12-11: V3 done.
- 2026-12-11: V4 done.
