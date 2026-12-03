# Terraform plugin tests

Use these conventions when writing or changing tests in this plugin.

## User interactions

- Exercise user interactions, such as opening a file, invoking an action, or formatting code.
- Invoke registered actions through `myFixture.testAction`. Look the action up with `com.intellij.openapi.actionSystem.ex.ActionUtil` and fail with a clear message when it is absent:

  ```kotlin
  val action = ActionUtil.getAction(actionId) ?: throw AssertionError("$actionId is not registered")
  myFixture.testAction(action)
  ```

- Get services through the project or application container. Let extension points create their implementations.
- Avoid constructing services, executors, or internal requests to bypass the interaction under test.
- Reuse `TfCommandLineServiceMock.instance` to simulate external commands and inspect execution. Do not create custom request mocks.

## Await action jobs

Run asynchronous tests inside `timeoutRunBlocking`.
Invoke editor actions in a narrow `withContext(Dispatchers.EDT)` block with the required lock context.
Await background work outside that block.

`yield()`, sleeps, and arbitrary delays do not prove completion.
Observing a command only proves that execution started.
If another operation needs a wait helper, expose a narrow suspendable method on its owner.
Await the operation jobs and their children. Do not join the service's lifetime job.

## Fixtures

The tests use JUnit 6 with `@TestApplication`.
A code insight test declares `sharedCodeInsightProjectFixture()` in its companion and `sharedCodeInsightFixture(projectFixture)` as an instance property.
The tests of a class share one project and one module. The fixture deletes the files of each test.
When the file type depends on the full file name, for example `terragrunt.hcl`, use [tfCodeInsightFixture](test/org/intellij/terraform/TfCodeInsightFixture.kt).
It keeps the exact file names.

The fixtures keep the files on disk, so `TfFmtFileAction` gets a real path for its EEL conversion.
Do not change `TfFmtFileAction` or its path conversion solely to accommodate test files.

## Setup and cleanup

- Use `@BeforeEach` and `@AfterEach` for resources that the fixture does not own. When several classes share a setup, write a fixture, for example [tfRunConfigurationFixture](test/org/intellij/terraform/runtime/TfRunConfigurationFixture.kt).
- Create each temporary executable in setup and delete it during teardown. Do not create unmanaged files in companion objects or static initializers.
- JUnit 6 runs `@AfterEach` also after a failed `@BeforeEach`, so check for fields that are not set. Run each cleanup step with `com.intellij.testFramework.common.runAll`. `runAll` keeps the later steps and the cleanup exceptions:

  ```kotlin
  @AfterEach
  fun tearDown() {
    runAll(
      { releaseMyResource() },
      { releaseOtherResource() },
    )
  }
  ```

- Await relevant jobs before restoring project trust or settings, or deleting files that those jobs can use.
- Clear `TfCommandLineServiceMock.instance` in setup and call `throwErrorsIfAny()` during teardown.

## Verification

Run the affected tests from the repository root. Name the test module and use a fully qualified class name:

```bash
./tests.cmd --module intellij.terraform.tests --test org.intellij.terraform.TfSafeModeTest
```

Replace the class name with the affected test. Use `lint_files` for changed Kotlin or Java files when the IDE tool is available.
