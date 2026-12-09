package com.intellij.flex.highlighting;

import com.intellij.flex.FlexTestOption;
import com.intellij.flex.FlexTestOptions;
import com.intellij.flex.util.ActionScriptDaemonAnalyzerTestCase;
import com.intellij.flex.util.FlexTestUtils;
import com.intellij.lang.javascript.JSTestOption;
import com.intellij.lang.javascript.JSTestOptions;
import com.intellij.openapi.project.Project;
import com.intellij.testFramework.PerformanceUnitTest;
import com.intellij.testFramework.junit5.StressTestApplication;
import com.intellij.testFramework.junit5.fixture.TestFixture;
import com.intellij.tools.ide.metrics.benchmark.Benchmark;
import com.jetbrains.performancePlugin.yourkit.YourKitProfilerHandler;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import static com.intellij.flex.util.FlexHeavyFixtures.flexHeavyProjectFixture;

@PerformanceUnitTest
@StressTestApplication
public class FlexHighlightingPerformanceTest extends ActionScriptDaemonAnalyzerTestCase {
  private static final TestFixture<Project> ourProjectFixture = flexHeavyProjectFixture();

  public FlexHighlightingPerformanceTest() {
    super(ourProjectFixture);
  }

  @Override
  protected void setUpJdk() {
    FlexTestUtils.setupFlexSdk(myModule, getTestName(false), getClass(), getTestRootDisposable());
  }

  @Override
  protected String getBasePath() {
    return "";
  }

  @NotNull
  @Override
  protected String getTestDataPath() {
    return FlexTestUtils.getTestDataPath(FlexHighlightingTest.BASE_PATH);
  }

  @Override
  protected String getExtension() {
    return "as";
  }

  private static final boolean doProfiling = false;
  
  @FlexTestOptions(FlexTestOption.WithFlexFacet)
  @JSTestOptions(JSTestOption.AllowAstAccess)
  @Test
  public void testPerformance() {
    if (doProfiling) YourKitProfilerHandler.startCPUProfiling();
    try {
      Benchmark.newBenchmark("Mxml highlighting",
                             () -> doTestFor(true, getTestName(false) + ".mxml", "UsingSwcStubs2.swc"))
        .start();
    }
    finally {
      if (doProfiling) YourKitProfilerHandler.captureCPUSnapshot();
    }
  }

}
