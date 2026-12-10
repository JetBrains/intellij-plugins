package org.jetbrains.qodana.staticAnalysis.sarif

import com.intellij.lang.html.HTMLLanguage
import com.intellij.lang.xml.XMLLanguage
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.openapi.util.registry.Registry
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFileFactory
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.psi.xml.XmlFile
import com.intellij.psi.xml.XmlTag
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.TestDisposable
import com.intellij.testFramework.junit5.fixture.projectFixture
import com.jetbrains.qodana.sarif.model.ArtifactLocation
import com.jetbrains.qodana.sarif.model.Location
import com.jetbrains.qodana.sarif.model.Message
import com.jetbrains.qodana.sarif.model.PhysicalLocation
import com.jetbrains.qodana.sarif.model.PropertyBag
import com.jetbrains.qodana.sarif.model.Region
import com.jetbrains.qodana.sarif.model.Result
import org.jetbrains.qodana.registry.QodanaRegistry
import org.jetbrains.qodana.staticAnalysis.sarif.fingerprints.BaselineEqualityV2
import org.jetbrains.qodana.staticAnalysis.sarif.fingerprints.additionalFingerprintData
import org.jetbrains.qodana.staticAnalysis.sarif.fingerprints.psi.PsiFingerprintDataExtractor
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@TestApplication
class XmlSemanticFingerprintsTest {
  companion object {
    private val projectFixture = projectFixture()
  }

  private val project get() = projectFixture.get()

  @TestDisposable
  lateinit var testRootDisposable: Disposable

  @BeforeEach
  fun setUp() {
    setXmlSemanticIdentityEnabled(true)
  }

  @Test
  fun testXmlProblemsHaveNoXmlSemanticIdentityWithoutTheRegistryKey() {
    setXmlSemanticIdentityEnabled(false)
    val props = PropertyBag()
    runReadActionBlocking {
      val psiFile = PsiFileFactory.getInstance(project).createFileFromText("plugin.xml", XMLLanguage.INSTANCE, """
        <idea-plugin>
          <extensions defaultExtensionNs="com.intellij">
            <extension point="com.intellij.foo" implementation="a.b.C"/>
          </extensions>
        </idea-plugin>
      """.trimIndent()) as XmlFile

      PsiFingerprintDataExtractor.extract(extensionTag(psiFile.rootTag ?: error("Missing root tag"))).storeIn(props)
    }

    assertNull(props[BaselineEqualityV2.ADDITIONAL_FINGERPRINT_DATA])
  }

  @Test
  fun testXmlAttributeValueFingerprintIgnoresFileRename() {
    val before = fingerprintState("META-INF/plugin-old.xml", """
      <idea-plugin>
        <extensions defaultExtensionNs="com.intellij">
          <extension point="com.intellij.foo" implementation="a.b.C"/>
        </extensions>
      </idea-plugin>
    """.trimIndent()) { rootTag ->
      extensionTag(rootTag).getAttribute("implementation")?.valueElement ?: error("Missing implementation attribute value")
    }
    val after = fingerprintState("META-INF/plugin-new.xml", """
      <idea-plugin>
        <extensions defaultExtensionNs="com.intellij">
          <extension point="com.intellij.foo" implementation="a.b.C"/>
        </extensions>
      </idea-plugin>
    """.trimIndent()) { rootTag ->
      extensionTag(rootTag).getAttribute("implementation")?.valueElement ?: error("Missing implementation attribute value")
    }

    assertMatchingFingerprints(before, after)
  }

  @Test
  fun testXmlTagFingerprintIgnoresFileMove() {
    val before = fingerprintState("old/META-INF/plugin.xml", """
      <idea-plugin>
        <extensions defaultExtensionNs="com.intellij">
          <extension point="com.intellij.foo" implementation="a.b.C"/>
        </extensions>
      </idea-plugin>
    """.trimIndent(), ::extensionTag)
    val after = fingerprintState("new/location/META-INF/plugin.xml", """
      <idea-plugin>
        <extensions defaultExtensionNs="com.intellij">
          <extension point="com.intellij.foo" implementation="a.b.C"/>
        </extensions>
      </idea-plugin>
    """.trimIndent(), ::extensionTag)

    assertMatchingFingerprints(before, after)
  }

  @Test
  fun testXmlTagFingerprintIgnoresNewRootTagAttribute() {
    val before = fingerprintState("META-INF/plugin.xml", """
      <idea-plugin>
        <extensions defaultExtensionNs="com.intellij">
          <extension point="com.intellij.foo" implementation="a.b.C"/>
        </extensions>
      </idea-plugin>
    """.trimIndent(), ::extensionTag)
    val after = fingerprintState("META-INF/plugin.xml", """
      <idea-plugin visibility="public">
        <extensions defaultExtensionNs="com.intellij">
          <extension point="com.intellij.foo" implementation="a.b.C"/>
        </extensions>
      </idea-plugin>
    """.trimIndent(), ::extensionTag)

    assertMatchingFingerprints(before, after)
  }

  @Test
  fun testXmlTagFingerprintIgnoresResourceBundleOfActions() {
    val before = fingerprintState("META-INF/plugin.xml", """
      <idea-plugin>
        <actions resource-bundle="messages.OldBundle">
          <action id="sample" class="a.b.SampleAction"/>
        </actions>
      </idea-plugin>
    """.trimIndent(), ::actionTag)
    val after = fingerprintState("META-INF/plugin.xml", """
      <idea-plugin>
        <actions resource-bundle="messages.NewBundle">
          <action id="sample" class="a.b.SampleAction"/>
        </actions>
      </idea-plugin>
    """.trimIndent(), ::actionTag)

    assertMatchingFingerprints(before, after)
  }

  @Test
  fun testXmlTagFingerprintIgnoresOrderOfRegistration() {
    val before = fingerprintState("META-INF/plugin.xml", """
      <idea-plugin>
        <extensions defaultExtensionNs="com.intellij">
          <lang.parserDefinition language="Sample" implementationClass="a.b.SampleParserDefinition"/>
        </extensions>
      </idea-plugin>
    """.trimIndent(), ::parserDefinitionTag)
    val after = fingerprintState("META-INF/plugin.xml", """
      <idea-plugin>
        <extensions defaultExtensionNs="com.intellij">
          <lang.parserDefinition language="Sample" implementationClass="a.b.SampleParserDefinition" order="first"/>
        </extensions>
      </idea-plugin>
    """.trimIndent(), ::parserDefinitionTag)

    assertMatchingFingerprints(before, after)
  }

  @Test
  fun testXmlTagFingerprintsOfRegistrationsWithDifferentImplementationClassesDoNotMatch() {
    val first = fingerprintState("META-INF/plugin.xml", """
      <idea-plugin>
        <extensions defaultExtensionNs="com.intellij">
          <lang.parserDefinition language="Sample" implementationClass="a.b.FirstParserDefinition"/>
        </extensions>
      </idea-plugin>
    """.trimIndent(), ::parserDefinitionTag)
    val second = fingerprintState("META-INF/plugin.xml", """
      <idea-plugin>
        <extensions defaultExtensionNs="com.intellij">
          <lang.parserDefinition language="Sample" implementationClass="a.b.SecondParserDefinition"/>
        </extensions>
      </idea-plugin>
    """.trimIndent(), ::parserDefinitionTag)

    assertDifferentFingerprints(first, second)
  }

  @Test
  fun testXmlTagFingerprintIgnoresClassChildTagsOfJpaPersistenceUnit() {
    val before = fingerprintState("META-INF/persistence.xml", """
      <persistence>
        <persistence-unit name="sample">
          <class>a.b.Second</class>
          <properties/>
        </persistence-unit>
      </persistence>
    """.trimIndent(), ::persistenceUnitPropertiesTag)
    val after = fingerprintState("META-INF/persistence.xml", """
      <persistence>
        <persistence-unit name="sample">
          <class>a.b.First</class>
          <class>a.b.Second</class>
          <properties/>
        </persistence-unit>
      </persistence>
    """.trimIndent(), ::persistenceUnitPropertiesTag)

    assertMatchingFingerprints(before, after)
  }

  @Test
  fun testXmlTextFingerprintIgnoresDependencyReorder() {
    val before = fingerprintState("pom.xml", """
      <project>
        <dependencies>
          <dependency>
            <groupId>sample.one</groupId>
            <artifactId>first</artifactId>
          </dependency>
          <dependency>
            <groupId>sample.two</groupId>
            <artifactId>target</artifactId>
          </dependency>
        </dependencies>
      </project>
    """.trimIndent()) { rootTag ->
      targetDependencyTag(rootTag).findFirstSubTag("groupId")?.value?.textElements?.single()
      ?: error("Missing groupId text")
    }
    val after = fingerprintState("pom.xml", """
      <project>
        <dependencies>
          <dependency>
            <groupId>sample.two</groupId>
            <artifactId>target</artifactId>
          </dependency>
          <dependency>
            <groupId>sample.one</groupId>
            <artifactId>first</artifactId>
          </dependency>
        </dependencies>
      </project>
    """.trimIndent()) { rootTag ->
      targetDependencyTag(rootTag).findFirstSubTag("groupId")?.value?.textElements?.single()
      ?: error("Missing groupId text")
    }

    assertMatchingFingerprints(before, after)
  }

  @Test
  fun testXmlTagFingerprintIgnoresNamespacePrefixRename() {
    val namespace = "http://www.springframework.org/schema/beans"
    val before = fingerprintState("spring.xml", """
      <beans xmlns:x="$namespace">
        <x:bean id="app"/>
      </beans>
    """.trimIndent()) { rootTag ->
      rootTag.subTags.single { it.localName == "bean" && it.getAttributeValue("id") == "app" }
    }
    val after = fingerprintState("spring.xml", """
      <beans xmlns:spring="$namespace">
        <spring:bean id="app"/>
      </beans>
    """.trimIndent()) { rootTag ->
      rootTag.subTags.single { it.localName == "bean" && it.getAttributeValue("id") == "app" }
    }

    assertMatchingFingerprints(before, after)
  }

  @Test
  fun testXmlAttributeFingerprintIgnoresFormattingAndAttributeOrderChanges() {
    val before = fingerprintState("META-INF/plugin.xml", """
      <idea-plugin><extensions defaultExtensionNs="com.intellij"><extension point="com.intellij.foo" implementation="a.b.C" id="sample"/></extensions></idea-plugin>
    """.trimIndent()) { rootTag ->
      extensionTag(rootTag).getAttribute("point") ?: error("Missing point attribute")
    }
    val after = fingerprintState("META-INF/plugin.xml", """
      <idea-plugin>
        <extensions defaultExtensionNs="com.intellij">
          <extension
            implementation="a.b.C"
            id="sample"
            point="com.intellij.foo"
          />
        </extensions>
      </idea-plugin>
    """.trimIndent()) { rootTag ->
      extensionTag(rootTag).getAttribute("point") ?: error("Missing point attribute")
    }

    assertMatchingFingerprints(before, after)
  }

  @Test
  fun testSimilarXmlSiblingsWithDifferentStableIdsDoNotMatch() {
    val xml = """
      <beans>
        <bean id="alpha"/>
        <bean id="beta"/>
      </beans>
    """.trimIndent()
    val alpha = fingerprintState("spring.xml", xml) { rootTag ->
      rootTag.subTags.single { it.localName == "bean" && it.getAttributeValue("id") == "alpha" }
    }
    val beta = fingerprintState("spring.xml", xml) { rootTag ->
      rootTag.subTags.single { it.localName == "bean" && it.getAttributeValue("id") == "beta" }
    }

    assertDifferentFingerprints(alpha, beta)
  }

  @Test
  fun testHtmlTagsHaveNoXmlSemanticIdentity() {
    val props = PropertyBag()
    runReadActionBlocking {
      val psiFile = PsiFileFactory.getInstance(project).createFileFromText(
        "index.html",
        HTMLLanguage.INSTANCE,
        "<body><div class=\"navigation-bar\"><style>padding-left: 10px</style></div></body>",
      )
      val styleTag = PsiTreeUtil.findChildrenOfType(psiFile, XmlTag::class.java).single { it.name == "style" }

      PsiFingerprintDataExtractor.extract(styleTag).storeIn(props)
    }

    assertNull(props.additionalFingerprintData().xmlSemanticIdentity)
  }

  private fun setXmlSemanticIdentityEnabled(enabled: Boolean) {
    Registry.get(QodanaRegistry.XML_SEMANTIC_IDENTITY_ENABLE_KEY).setValue(enabled, testRootDisposable)
  }

  private fun fingerprintState(
    filePath: String,
    xml: String,
    selector: (XmlTag) -> PsiElement,
  ): FingerprintState = runReadActionBlocking {
    val psiFile = PsiFileFactory.getInstance(project)
      .createFileFromText(filePath.substringAfterLast('/'), XMLLanguage.INSTANCE, xml) as XmlFile
    val rootTag = psiFile.rootTag ?: error("Missing root tag")
    val element = selector(rootTag)

    val props = PropertyBag()
    PsiFingerprintDataExtractor.extract(element).storeIn(props)
    val xmlSemanticIdentity = props.additionalFingerprintData().xmlSemanticIdentity?.identity
                              ?: error("Missing XML semantic identity")

    val result = Result()
      .withRuleId("XmlInspection")
      .withMessage(Message().withText("XML problem"))
      .withLocations(listOf(location(filePath, xml, element)))
    result.properties = props

    FingerprintState(
      baselineV2 = BaselineEqualityV2.calculate(result),
      xmlSemanticIdentity = xmlSemanticIdentity,
    )
  }

  private fun location(filePath: String, xml: String, element: PsiElement): Location {
    val offset = element.textRange.startOffset
    val startLine = xml.substring(0, offset).count { it == '\n' } + 1
    val lineStartOffset = xml.substring(0, offset).lastIndexOf('\n').let { index -> if (index == -1) 0 else index + 1 }
    val startColumn = offset - lineStartOffset + 1

    return Location().withPhysicalLocation(
      PhysicalLocation()
        .withArtifactLocation(ArtifactLocation().withUri(filePath))
        .withRegion(
          Region()
            .withSourceLanguage("XML")
            .withStartLine(startLine)
            .withStartColumn(startColumn)
            .withCharLength(element.textLength)
        )
    )
  }

  private fun extensionTag(rootTag: XmlTag): XmlTag {
    return rootTag.findFirstSubTag("extensions")
             ?.subTags
             ?.single { it.localName == "extension" && it.getAttributeValue("point") == "com.intellij.foo" }
           ?: error("Missing extension tag")
  }

  private fun actionTag(rootTag: XmlTag): XmlTag {
    return rootTag.findFirstSubTag("actions")?.findFirstSubTag("action") ?: error("Missing action tag")
  }

  private fun parserDefinitionTag(rootTag: XmlTag): XmlTag {
    return rootTag.findFirstSubTag("extensions")?.findFirstSubTag("lang.parserDefinition") ?: error("Missing parser definition tag")
  }

  private fun persistenceUnitPropertiesTag(rootTag: XmlTag): XmlTag {
    return rootTag.findFirstSubTag("persistence-unit")?.findFirstSubTag("properties") ?: error("Missing properties tag")
  }

  private fun targetDependencyTag(rootTag: XmlTag): XmlTag {
    return rootTag.findFirstSubTag("dependencies")
             ?.subTags
             ?.single {
               it.localName == "dependency" &&
               it.findFirstSubTag("groupId")?.value?.trimmedText == "sample.two" &&
               it.findFirstSubTag("artifactId")?.value?.trimmedText == "target"
             }
           ?: error("Missing target dependency tag")
  }

  private fun assertMatchingFingerprints(before: FingerprintState, after: FingerprintState) {
    assertEquals(before.xmlSemanticIdentity, after.xmlSemanticIdentity)
    assertEquals(before.baselineV2, after.baselineV2)
  }

  private fun assertDifferentFingerprints(first: FingerprintState, second: FingerprintState) {
    assertNotEquals(first.xmlSemanticIdentity, second.xmlSemanticIdentity)
    assertNotEquals(first.baselineV2, second.baselineV2)
  }

  private data class FingerprintState(
    val baselineV2: String,
    val xmlSemanticIdentity: String,
  )
}
