// Copyright 2000-2019 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package com.intellij.flex.parser;

import com.intellij.flex.util.FlexTestUtils;
import com.intellij.lang.javascript.flex.importer.FlexImporter;
import com.intellij.openapi.util.io.FileUtil;
import com.intellij.openapi.util.text.StringUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class FlexImporterTest {
  private String testMethodName;

  @BeforeEach
  void setUp(TestInfo testInfo) {
    testMethodName = testInfo.getTestMethod().orElseThrow().getName();
  }


  @Test
  public final void testAbc() throws Exception {
    doTestFor("builtin.abc");
  }

  @Test
  public final void testEmptySwf() throws Exception {
    doTestFor("Assets.swf");
  }

  @Test
  public final void testHelloWorld() throws Exception {
    doTestFor("HelloWorld.swc");
  }

  @Test
  public final void testDoNotCreateNsReference() throws Exception {
    doTestFor("debugger-0.2alpha2.swc");
  }

  @Test
  public final void testSwf() throws Exception {
    doTestFor("employeedirectory.swf");
  }

  @Test
  public final void testParamNames() throws Exception {
    doTestFor("ParamNames.swc");
  }

  @Test
  public final void testCustomNsForMethod() throws Exception {
    doTestFor("Lib1.swc");
  }

  @Test
  public final void testAlchemy() throws Exception {
    doTestFor("Alchemy.swc");
  }

  @Test
  public final void testGenericSyntax() throws Exception {
    doTestFor("PlayerGlobal10.swc");
  }

  @Test
  public final void testObfuscated() throws Exception {
    doTestFor("Obfuscated.swc");
  }

  @Test
  public final void testAirGlobal_1_5() throws Exception {
    doTestFor("airglobal_1_5.swc");
  }

  @Test
  public final void testDs() throws Exception {
    doTestFor("ds.swc");
  }

  @Test
  public final void testHotbook() throws Exception {
    doTestFor("hotbook.swf");
  }

  private void doTestFor(final String fileName) throws IOException {
    final File file = new File(getTestDataPath() + fileName);
    final byte[] contents;

    if (file.getName().endsWith(".swc")) {
      try (ZipFile zipFile = new ZipFile(file)) {
        final ZipEntry zipEntry = zipFile.getEntry("library.swf");
        final InputStream inputStream = zipFile.getInputStream(zipEntry);
        contents = FileUtil.loadBytes(inputStream, (int)zipEntry.getSize());
        inputStream.close();
      }
    }
    else {
      contents = FileUtil.loadFileBytes(file);
    }

    String result = FlexImporter.buildInterfaceFromStream(new ByteArrayInputStream(contents));
    String resultFileName = getTestDataPath() + fileName + ".txt";

    try {
      String expected =
        StringUtil.convertLineSeparators(FileUtil.loadFile(new File(resultFileName), StandardCharsets.UTF_8));

      assertEquals(expected, result, "interface stubs do not match");

      result = FlexImporter.dumpContentsFromStream(new ByteArrayInputStream(contents), testMethodName.equals("testAbc"));
      resultFileName = getTestDataPath() + fileName + ".il";
      expected =
        StringUtil.convertLineSeparators(FileUtil.loadFile(new File(resultFileName), StandardCharsets.UTF_8));

      assertEquals(expected, result);
    }
    catch (IOException ex) {
      if (!new File(resultFileName).exists()) {
        FileUtil.writeToFile(new File(resultFileName), result);
        System.out.println("File " + resultFileName + " was created");
        throw ex;
      }
    }
  }

  public static String getTestDataPath() {
    return FlexTestUtils.getTestDataPath("flex_importer") + "/";
  }
}
