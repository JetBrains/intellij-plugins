# Angular Split Mode Migration Plan

Issue: [WEB-80007](https://youtrack.jetbrains.com/issue/WEB-80007). It depends on [IJPL-258142](https://youtrack.jetbrains.com/issue/IJPL-258142), which is resolved.

## Target

- Kind: plugin
- Plugin id or platform module: `AngularJS` (root module `intellij.angular.plugin`)
- Plan root: `contrib/Angular/angular-plugin`
- Root descriptor or owning module: `contrib/Angular/angular-plugin/resources/META-INF/plugin.xml`
- Last verified: 2026-12-14, `master-dis` on `origin/master` of 2026-12-14

## Current Split State

- Loading mode: split. `intellij.angular.common` loads on the frontend and on the backend. `intellij.angular.backend` loads only where `intellij.javascript.backend` loads.
- Architecture generation: v2.
- Root descriptor state: the root `plugin.xml` holds `<dependencies>` on two plugins and one `dependencySupport` extension. Both are safe on the frontend. The module-layout worker asks for a metadata-only root; this plan keeps them, because a v2 plugin may declare its plugin dependencies there.
- Content modules: `intellij.angular.common`, `intellij.angular.backend`, `intellij.angular.free` (required), `intellij.angular.tslint`.
- Frontend product: `intellij.platform.frontend.split` bundles the Angular plugin and the HtmlTools plugin. The DataGrip and JetBrains Light frontends exclude both.
- Evidence: the packaging test (`//build/tests/smoke:all-products-packaging_test`), including its frontend plugin dependency check, and `ProductModulesXmlConsistencyTest`.

## Refactoring Overview

- Goal: the frontend parses and highlights Angular templates and runs the Angular typing behavior locally. Resolve, indexes, inspections and the TypeScript service stay on the backend.
- Target architecture: one plugin. `intellij.angular.common` holds the languages, file types, lexers, parsers, element types, PSI, syntax highlighters, formatters and part of the editor behavior. `intellij.angular.backend` depends on it and keeps the model.
- Language selection: no new transport. `WebFrameworkHtmlLanguageSubstitutor` selects the Angular template language on the backend. `FrontendLanguageSubstitutor` (`remote-dev/cwm-guest`) gives the same language to the frontend.
- Precedent: `dbfe0b507b935` (WEB-80635) moved the Vue language core to `intellij.vuejs.common` in the same way.
- Scope boundaries: no basic Angular plugin for JetBrains Light. No RPC. No frontend resolve.
- Planned milestone checklist:
  - [ ] M6. Check the split mode by hand, with the testing checklist of the language split guide.
- Current milestone: M6.
- Finished milestones:
  - [x] M1. The commit "move XmlASTWrapperPsiElement to intellij.javascript.web.common" moves `XmlASTWrapperPsiElement` to `intellij.javascript.web.common`. Evidence: Bazel build.
  - [x] M2. The commit "cut the Angular language code from the Angular model" cuts the language code from the model in place. Evidence: 2378 Angular tests, 0 failed.
  - [x] M3. The commit "move the Angular language core to the new module intellij.angular.common" moves the language core to `intellij.angular.common`. Evidence: Bazel build, 2593 Angular tests, 0 failed, the packaging test.
  - [x] HtmlTools. The commit "move the HtmlTools code and registrations to the new content module intellij.html.tools.backend" moves the HtmlTools code and registrations to `intellij.html.tools.backend`. The required module `intellij.angular.free` depends on the HtmlTools plugin. Evidence: 226 HtmlTools tests, the packaging test.
  - [x] M4. The commit "bundle the Angular and HtmlTools plugins in the split-mode frontend" adds the Angular and HtmlTools plugins to the frontend product. Evidence: the packaging test, `ProductModulesXmlConsistencyTest`.
  - [x] M5. The blocks typed handler, the in-element comment typed handler and commenter, and the block word selection handler move to `intellij.angular.common`, as JS registers its typing handlers in `intellij.javascript.common`. Evidence: the full Angular test suite.
  - [x] M5b. The interpolation braces typed handler, the template folding builder and the color settings page move to `intellij.angular.common`. `JSInjectionBracesUtil` moves to `intellij.javascript.common`. Upstream WEB-80635 moved `XmlCodeFoldingBuilder`, `XmlFoldingBuilder` and the XML and HTML folding registrations to `intellij.xml.ui.common`, and `XmlEntityRefUtil` to `intellij.xml.psi.impl`. Evidence: Bazel build, the editor, typing and folding tests, the packaging test.

## Current In-Progress Task

- Status: blocked
- Active feature slice or milestone: M6
- Current worker: none
- Objective: confirm the split mode in a running IDE.
- Files, descriptors, modules, or entry points in scope: none.
- Decisions already made: see the decisions below.
- Last completed step: M5.
- Next concrete step: run `{ANY IDE} Split (dev build)`, open an Angular template, and compare "View PSI Structure of Current File..." on the frontend and on the host.
- Expected evidence or validation: identical PSI trees, an empty stub tree on the frontend, Angular highlighting without a backend round trip.
- Stop or handoff condition: none.
- Open questions or blockers: an agent cannot drive a split-mode IDE in this environment.

### Decisions

- `Angular2PsiResolveSupport` is an open application service in the common module. The PSI asks it for the component class of a template, the pipe call type, the pipe `transform` check, `strictTemplates`, and the types and the use scope of the template variables. The default gives no result; `Angular2BackendPsiResolveSupport` overrides it.
- `Angular2HtmlNgContentSelector.selector` became a backend extension property, because `Angular2DirectiveSelector` needs the model. The PSI gives `selectorText`. The developer decided not to cache the selector or move the selector types.
- The template file element type reads its stub version from the `languageStubDefinition` of `Angular2Html`, which only the backend registers.
- `intellij.angular.common` has `visibility="internal"`, because the Rider JavaScript appender uses it.
- The frontend gets the PolyContext of each open file from the backend through `PolyContextCustomDataSynchronizer` in `intellij.platform.polySymbols`. The manual check found that the frontend had no PolyContext before this change.
- The template syntax and the Angular version checks read the `@angular/core` version through `PolyContext.getPackageVersion` (WEB-81032). `intellij.angular.common` registers the package with `rescanOnChange`. `PolyContextCustomDataSynchronizer` sends the version of each package that the backend registers. The frontend reads `rescanOnChange` from its own registration, so a change of the `@angular/core` version reparses the open files there. The Angular web-types files no longer set the `angular-template-syntax` and `angular-version` contexts. An `angular-template-syntax` or `angular-version` context from a `.ws-context` file still wins over the version.
- `AngularIcons` and `icons/angular2.svg` are in the common module. The backend keeps a copy of the SVG, because the web-types files and the backend actions load the icon by path from the backend module. The `icon-robots.txt` of the backend skips the copy, so the icon class generator makes no second class.

## Module And Descriptor Inventory

- Module or descriptor: `intellij.angular.plugin`
  - Effective kind: shared
  - Runtime role: plugin container
  - Compile/runtime dependencies: plugins `com.intellij.modules.jetbrains`, `JavaScript`
  - Evidence: the packaging test
- Module or descriptor: `intellij.angular.common`
  - Effective kind: shared
  - Runtime role: language core and editor behavior
  - Compile/runtime dependencies: `intellij.angular.free`, the modules of the basic JavaScript plugin, `intellij.javascript.web.common`, XML, PolySymbols, platform
  - Evidence: the generated descriptor dependencies; the frontend plugin dependency check of the packaging test
- Module or descriptor: `intellij.javascript.frontend.split` (JavaScript plugin)
  - Effective kind: frontend, split mode only
  - Runtime role: runs the comment, selection, brace and move actions on the frontend in the files of every template dialect whose `WebFrameworkHtmlDialect.runsEditorActionsOnFrontend` is `true`. Angular and Vue set it.
  - Evidence: the packaging test; the manual check found these actions slow before the customizations
- Module or descriptor: `intellij.angular.free`
  - Effective kind: shared
  - Runtime role: free tier notification, Angular context web types
  - Compile/runtime dependencies: plugin `HtmlTools`, PolySymbols, `intellij.platform.trialPromotion.common`
  - Evidence: the frontend plugin dependency check of the packaging test
- Module or descriptor: `intellij.angular.backend`
  - Effective kind: backend
  - Runtime role: model, resolve, indexes, inspections, completion, TypeScript service
  - Compile/runtime dependencies: `intellij.angular.common`, `intellij.javascript.backend`, `intellij.javascript.web`, `intellij.css.backend`, `intellij.html.tools.backend`
  - Evidence: the generated descriptor dependencies

## Feature Inventory

- Feature: language core, formatting and code style
  - Entry points: `fileType`, `lang.parserDefinition`, `lang.syntaxHighlighterFactory`, `lang.syntaxHighlighter`, `braceMatcher`, `lang.braceMatcher`, `quoteHandler`, `html.embeddedContentSupport`, `metaLanguageProvider`, `tree.CustomLanguageASTComparator`, `lang.elementManipulator`, `lang.formatter`, `fileIndentOptionsProvider`, `lang.rearranger`, `langCodeStyleSettingsProvider`, `additionalTextAttributes`, `JavaScript.commonHandlersFactory`
  - Current owner: `intellij.angular.common`
  - State: partial (not checked in a running split-mode IDE)
  - Next worker: none
  - Evidence: the Angular tests and the packaging test
- Feature: typing behavior and folding
  - Entry points: `typedHandler` (`Angular2HtmlBlocksTypedHandler`, `Angular2InElementCommentTypedHandler`, `Angular2BracesInterpolationTypedHandler`), `multiLangCommenter`, `extendWordSelectionHandler`, `lang.foldingBuilder` (`Angular2HtmlFoldingBuilder`), `css.embeddedCssProvider` (`Angular2EmbeddedCssProvider`)
  - Current owner: `intellij.angular.common`
  - State: partial (not checked in a running split-mode IDE)
  - Next worker: none
  - Evidence: the Angular tests
- Feature: color settings page
  - Entry points: `colorSettings` (`Angular2ColorsAndFontsPage`)
  - Current owner: `intellij.angular.common`
  - State: partial (not checked in a running split-mode IDE)
  - Next worker: none
  - Evidence: Bazel build; see the icon decision above
- Feature: resolve, indexes, inspections, completion, TypeScript service
  - Entry points: the rest of `intellij.angular.backend.xml`
  - Current owner: `intellij.angular.backend`
  - State: not-applicable
  - Next worker: none
  - Evidence: the language split guide keeps resolve and indexes on the backend

## Remaining Work

- [ ] M6: a manual split-mode check with the testing checklist.
- [ ] Next step after WEB-80007, tracked in [WEB-81010](https://youtrack.jetbrains.com/issue/WEB-81010): give the frontend the Angular block definitions (`ng-blocks`).
  - The manual check found that the backend sends the folds of the `@if`, `@for`, `@switch` and `@defer` blocks with a delay. The frontend folds only the tags at once.
  - Cause: `getAngular2HtmlBlocksConfig` gets the blocks from a PolySymbols query. Only the backend loads the Angular web-types files, through `PackageJsonPolySymbolsRegistryManager` and the npm package version. On the frontend the config is empty.
  - The same gap affects the selection of a block chain in `AngularBlockExtendWordSelectionHandler` and the block spacing in `Angular2HtmlFormattingHelper`.
  - The developer decided that the fix needs a refactoring of the web-types loading, and that it is a separate task.
  - [WEB-81042](https://youtrack.jetbrains.com/issue/WEB-81042) moves the blocks from the web-types files to Kotlin-built symbols in `intellij.angular.common`, so the frontend query gets them. A manual split-mode check of the folds and of Extend Selection is still open.

## Blockers

- None, except the manual check of M6.

## Validation

- Lint or inspections: the plugin model validation of `plugin-model-tool`.
- Build or tests: Bazel build of all dependent modules; the Angular test suite; 226 HtmlTools tests; the packaging test; `ProductModulesXmlConsistencyTest`.
- Split-mode proof: not run.
- Refactoring outcome: real implementation moved
- Residual risk: the template file types depend on the language substitution of the backend. If the frontend gets no substitution for a file, it shows the file as HTML. On the frontend the PSI gets no model, so a frontend feature that reads `Angular2HtmlBlock.definition` gets the block config only from the PolySymbols queries that the frontend can run. The frontend folds the tags of Angular templates locally, but not the blocks, because it has no block definitions. Plain HTML files fold on the frontend through `intellij.xml.ui.common`.

## Change Log

- 2026-12-10: inventory and plan.
- 2026-12-10: M1 to M5 done; the HtmlTools split added; M6 blocked on a manual check.
- 2026-12-10: M5b done; the braces, folding and color page blockers resolved.
- 2026-12-10: the PolyContext of each open file now reaches the frontend; M6 must run again.
- 2026-12-10: M6 steps 1 to 4 pass, except the comment and extend selection actions; `intellij.angular.frontend.split` added for them.
- 2026-12-11: M6 step 4 passes. Step 5 shows that the block folds come from the backend with a delay; recorded as a next step after WEB-80007.
- 2026-12-11: `Angular2EmbeddedCssProvider` moved to `intellij.angular.common`, so the CSS editor handlers run in Angular templates on the frontend. Found during the Vue inventory (WEB-76545).
- 2026-12-11: the Angular and Vue action customizations moved to `intellij.javascript.frontend.split`; `intellij.angular.frontend.split` is gone. `intellij.angular.common` depends on `com.intellij.modules.ultimate`, so IDEA Free does not load it; the JetBrains Client declares the module. The GoLand frontend excludes the Angular plugin, because the GoLand host does not bundle it.
- 2026-12-14: the template syntax comes from the `@angular/core` version of the PolyContext package API (WEB-81032), not from the web-types contexts.
- 2026-12-14: the Angular blocks are Kotlin-built symbols in `intellij.angular.common` (WEB-81042); the frontend query of `ng-blocks` gets them.
- 2026-12-14: the other static Angular symbols are Kotlin-built symbols in `intellij.angular.common` too (WEB-81042). Only `angular-context` is still a web-types file. The JS types of the symbols resolve only on the backend.
