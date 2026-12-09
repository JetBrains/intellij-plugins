// Copyright 2000-2024 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.lang

import com.intellij.codeInsight.editorActions.XmlTagNameSynchronizer
import com.intellij.lang.javascript.TrackFailedTestExtension
import com.intellij.lang.javascript.psi.JSArrayLiteralExpression
import com.intellij.lang.javascript.psi.JSCallExpression
import com.intellij.lang.javascript.psi.JSFunctionItem
import com.intellij.lang.javascript.psi.JSLiteralExpression
import com.intellij.lang.javascript.psi.JSObjectLiteralExpression
import com.intellij.lang.javascript.psi.JSParenthesizedExpression
import com.intellij.lang.javascript.psi.JSProperty
import com.intellij.lang.javascript.psi.JSReferenceExpression
import com.intellij.lang.javascript.psi.JSVarStatement
import com.intellij.lang.javascript.psi.ecma6.TypeScriptFunction
import com.intellij.lang.javascript.psi.ecma6.TypeScriptPropertySignature
import com.intellij.lang.javascript.psi.impl.JSReferenceExpressionImpl
import com.intellij.lang.javascript.psi.stubs.JSImplicitElement
import com.intellij.openapi.util.text.StringUtil
import com.intellij.polySymbols.PolySymbol
import com.intellij.polySymbols.search.PsiLinkedPolySymbol
import com.intellij.polySymbols.testFramework.assertUnresolvedReference
import com.intellij.polySymbols.testFramework.checkGotoDeclaration
import com.intellij.polySymbols.testFramework.moveToOffsetBySignature
import com.intellij.polySymbols.testFramework.multiResolveSymbolReference
import com.intellij.polySymbols.testFramework.renderLookupItems
import com.intellij.polySymbols.testFramework.resolveReference
import com.intellij.polySymbols.testFramework.resolveToPolySymbolSource
import com.intellij.polySymbols.testFramework.symbolAtCaret
import com.intellij.polySymbols.utils.PolySymbolDeclaredInPsi
import com.intellij.polySymbols.utils.asSingleSymbol
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiManager
import com.intellij.psi.impl.source.PsiFileImpl
import com.intellij.psi.xml.XmlAttribute
import com.intellij.testFramework.fixtures.CodeInsightTestFixture
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.util.asSafely
import org.assertj.core.api.Assertions.assertThat
import org.jetbrains.vuejs.VueFixture
import org.jetbrains.vuejs.VueTestMode
import org.jetbrains.vuejs.VueTsConfigFile
import org.jetbrains.vuejs.codeInsight.VueJSSpecificHandlersFactory
import org.jetbrains.vuejs.config.VueCompilerOptions
import org.jetbrains.vuejs.lang.VueTestModule.VUE_2_5_3
import org.jetbrains.vuejs.lang.VueTestModule.VUE_2_6_10
import org.jetbrains.vuejs.lang.expr.psi.VueJSVForExpression
import org.jetbrains.vuejs.model.VueComponent
import org.jetbrains.vuejs.model.VueModelManager
import org.jetbrains.vuejs.model.VueSymbol
import org.jetbrains.vuejs.vueFixture
import org.jetbrains.vuejs.web.scopes.VueBindingShorthandSymbol
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

@TestApplication
class VueGotoDeclarationTest :
  VueGotoDeclarationWithPluginTestBase() {

  @TestApplication
  class WithTsGoProxyTest :
    VueGotoDeclarationWithPluginTestBase(testMode = VueTestMode.TS_GO_PROXY)

  @TestApplication
  class WithoutServiceTest :
    VueGotoDeclarationTestBase(testMode = VueTestMode.NO_PLUGIN)
}

abstract class VueGotoDeclarationWithPluginTestBase(
  testMode: VueTestMode = VueTestMode.DEFAULT,
) : VueGotoDeclarationTestBase(testMode = testMode) {

  @RegisterExtension
  @JvmField
  val rule: TrackFailedTestExtension = TrackFailedTestExtension(
    "testResolveLocallyInsideComponent",
  )
}

abstract class VueGotoDeclarationTestBase(
  testMode: VueTestMode = VueTestMode.DEFAULT,
) {

  protected val vue: VueFixture by vueFixture("gotoDeclaration", testMode = testMode)

  private fun doGotoDeclarationInternalTest(
    fromSignature: String,
    declarationSignature: String,
    expectedFileName: String? = null,
    vararg fileData: Pair<String, String>,
  ) {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      for ((fileName, fileContent) in fileData) {
        configureByText(fileName, fileContent)
      }

      checkGotoDeclaration(
        fromSignature = fromSignature,
        declarationSignature = declarationSignature,
        expectedFileName = expectedFileName,
      )
    }
  }

  @Test
  fun testResolveInjectionToPropInObject() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("ResolveToPropInObject.vue", """
<template>
    <div class="list">
        <ul>
            <li>
                {{ <caret>message25620 }}
            </li>
        </ul>
    </div>
</template>

<script>
  export default {
    name: 'list',
    props: {message25620: {}}
  }
  let message25620 = 111;
</script>""")
      val reference = file.findReferenceAt(editor.caretModel.offset)
      assertNotNull(reference)
      assertTrue(reference is JSReferenceExpression)
      val resolver = VueJSSpecificHandlersFactory().createReferenceExpressionResolver(
        reference as JSReferenceExpressionImpl, true)
      val results = resolver.resolve(reference, false)
      assertEquals(1, results.size)
      assertTrue(results[0].element!!.parent!! is JSProperty)
      assertEquals("message25620", (results[0].element!!.parent!! as JSProperty).name)
    }
  }

  @Test
  fun testResolveUsageInAttributeToPropInArray() {
    doGotoDeclarationInternalTest(
      fromSignature = "+ <caret>message25620Arr",
      declarationSignature = "props: ['<caret>message25620Arr']",
      expectedFileName = "ResolveToPropInObject.vue",
      "ResolveToPropInObject.vue" to """
<template>
  <list25620 v-text="'prefix' + <caret>message25620Arr + 'postfix'">
  Text
  </list25620>
</template>

<script>
  export default {
    name: 'list25620',
    props: ['message25620Arr']
  }
</script>""",
    )
  }

  @Test
  fun testResolveAttributeInPascalCaseUsageInPropsArray() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("ResolveAttributeInPascalCaseUsageInPropsArray.vue", """
<template>
  <list25620 <caret>pascalCase">
  Text
  </list25620>
</template>

<script>
  export default {
    name: 'list25620',
    props: ['pascalCase']
  }
  let message25620 = 111;
</script>""")
      val literal = polySymbolSourceAtCaret()
      assertInstanceOf(JSLiteralExpression::class.java, literal)
      assertInstanceOf(JSArrayLiteralExpression::class.java, literal!!.parent)
      assertEquals("'pascalCase'", literal.text)
    }
  }

  @Test
  fun testResolveIntoComputedProperty() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("ResolveIntoComputedProperty.vue", """
<template>
{{<caret>testRight}}
</template>
<script>
export default {
  name: 'childComp',
  props: {'myMessage': {}},
  computed: {
    testWrong: 111,
    testRight: function() {}
  }
}
</script>""")
      val property = polySymbolSourceAtCaret()
      assertInstanceOf(JSFunctionItem::class.java, (property as JSImplicitElement).context)
      assertEquals("testRight", (property.context as JSFunctionItem).name)
    }
  }

  @Test
  fun testResolveIntoComputedES6FunctionProperty() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("ResolveIntoComputedES6FunctionProperty.vue", """
<template>
{{<caret>testRight}}
</template>
<script>
export default {
  name: 'childComp',
  props: {'myMessage': {}},
  computed: {
    testWrong: 111,
    testRight() {}
  }
}
</script>""")
      val reference = getReferenceAtCaretPosition()
      assertNotNull(reference)
      val property = reference!!.resolve()
      assertInstanceOf(JSFunctionItem::class.java, (property as JSImplicitElement).context)
      assertEquals("testRight", (property.context as JSFunctionItem).name)
    }
  }

  @Test
  fun testResolveIntoMethodsFromBoundAttributes() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("child.vue", """
<template>
</template>
<script>
export default {
  name: 'childComp',
  props: {'myMessage': {}},
  methods: {
    reverseMessage() {
      return this.myMessage.reverse()
    }
  }
}
</script>""")
      configureByText("ResolveIntoMethodsFromBoundAttributes.vue", """
<template>
    <child-comp v-bind:my-message="me215t<caret>hod"></child-comp>
</template>
<script>
import ChildComp from 'child.vue'
export default {
  components: {ChildComp},
  name: 'parent',
  methods: {
    me215thod: function () {
      return 'something!'
    }
  }
}
</script>""")
      val reference = getReferenceAtCaretPosition()
      assertNotNull(reference)
      val property = reference!!.resolve()?.let { if (it is JSImplicitElement) it.context else it }
      assertInstanceOf(JSProperty::class.java, property)
      assertEquals("me215thod", (property as JSProperty).name)
    }
  }

  @Test
  fun testResolveLocallyInsideComponentPropsArray() {
    doGotoDeclarationInternalTest(
      fromSignature = "this.<caret>parentMsg",
      declarationSignature = "['<caret>parentMsg'",
      expectedFileName = "ResolveLocallyInsideComponentPropsArray.vue",
      "ResolveLocallyInsideComponentPropsArray.vue" to """
<script>
export default {
  name: 'parent',
  props: ['parentMsg', 'parentSize'],
  computed: {
    normalizedSize: function () {
      return this.<caret>parentMsg.trim().toLowerCase()
    }
  }
}</script>""",
    )
  }

  @Test
  fun testResolveLocallyInsideComponentPropsArrayRefVariant() {
    doGotoDeclarationInternalTest(
      fromSignature = "this.<caret>parentMsg",
      declarationSignature = "['<caret>parentMsg'",
      expectedFileName = "ResolveLocallyInsideComponentPropsArrayRefVariant.vue",
      "ResolveLocallyInsideComponentPropsArrayRefVariant.vue" to """
<script>
let props = ['parentMsg', 'parentSize'];
export default {
  name: 'parent',
  props: props,
  computed: {
    normalizedSize: function () {
      return this.<caret>parentMsg.trim().toLowerCase()
    }
  }
}</script>""",
    )
  }

  @Test
  fun testResolveLocallyInsideComponentArrayFunctionInsideExport() {
    doGotoDeclarationInternalTest(
      fromSignature = "this.<caret>parentMsg",
      declarationSignature = "['<caret>parentMsg'];",
      expectedFileName = "ResolveLocallyInsideComponentArrayFunctionInsideExport.vue",
      "ResolveLocallyInsideComponentArrayFunctionInsideExport.vue" to """
<script>
let props = ['parentMsg'];

export default {
  name: 'parent',
  props: props,
  methods: {
    oneMethod: () => {
      return this.<caret>parentMsg * 3;
    }
  }
}</script>""",
    )
  }

  @Test
  fun testResolveLocallyInsideComponent() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {

      doTestResolveLocallyInsideComponent("""
<script>
export default {
  name: 'parent',
  props: {parentMsg: {}, parentSize: {}},
  computed: {
    normalizedSize: function () {
      return this.<caret>parentMsg.trim().toLowerCase()
    }
  }
}</script>
""", "parentMsg")

      doTestResolveLocallyInsideComponent("""
<script>
let props = {parentMsg: {}, parentSize: {}};
export default {
  name: 'parent',
  props: props,
  computed: {
    normalizedSize: function () {
      return this.<caret>parentMsg.trim().toLowerCase()
    }
  }
}</script>
""", "parentMsg")

      doTestResolveLocallyInsideComponent("""
<script>
let props = {parentMsg: {}, parentSize: {}};
export default {
  name: 'parent',
  props: props,
  methods: {
    normalizedSize() {
      return this.<caret>parentMsg.trim().toLowerCase()
    }
  }
}</script>
""", "parentMsg")

      doTestResolveLocallyInsideComponent("""
<script>
let props = {parentMsg: {}, parentSize: {}};
let methods = {
    wise() {
      return this.<caret>normalizedSize() / 2;
    }
  };
let computedProps = {
    normalizedSize() {
      return this.parentMsg.trim().toLowerCase()
    }
  };
export default {
  name: 'parent',
  props: props,
  computedProps: computedProps,
  methods: methods
}</script>
""", "normalizedSize")

      doTestResolveLocallyInsideComponent("""
<script>
let props = {parentMsg: {}, parentSize: {}};

function wouldBeUsedLater() {
  return this.<caret>parentMsg * 3;
}

export default {
  name: 'parent',
  props: props,
}</script>
""", "parentMsg")

      doTestResolveLocallyInsideComponent("""
<script>
let props = ['parentMsg'];

let wouldBeUsedLater = () => {
  return this.<caret>parentMsg * 3;
}

export default {
  name: 'parent',
  props: props,
}</script>
""", null)

      doTestResolveLocallyInsideComponent("""
<template>{{<caret>groceryList}}</template>
<script>
let props = ['parentMsg'];

export default {
  name: 'parent',
  props: props,
  data: {
    groceryList: {}
  }
}</script>
""", "groceryList")

      doTestResolveLocallyInsideComponent("""
<script>
let props = ['parentMsg'];

export default {
  name: 'parent',
  props: props,
  methods: {
    callMum() {
      return this.<caret>groceryList;
    }
  }
  data: {
    groceryList: {}
  }
}</script>
""", "groceryList")

      doTestResolveLocallyInsideComponent("""
<template>{{<caret>groceryList}}</template>
<script>
let props = ['parentMsg'];

export default {
  name: 'parent',
  props: props,
  data: () => ({
    groceryList: {}
  })
}</script>
""", "groceryList")

      doTestResolveLocallyInsideComponent("""
<template>{{<caret>groceryList}}</template>
<script>
let props = ['parentMsg'];

export default {
  name: 'parent',
  props: props,
  data:
    () => {
            return {
              groceryList: {}
            }
          }
}</script>
""", "groceryList")

      doTestResolveLocallyInsideComponent("""
<template>{{groceryList.<caret>carrot}}</template>
<script>
let props = ['parentMsg'];

export default {
  name: 'parent',
  props: props,
  data:
    function () {
            return {
              groceryList: {
                carrot: {}
              }
            }
          }
}</script>
""", "carrot")
    }
  }

  private fun CodeInsightTestFixture.doTestResolveLocallyInsideComponent(text: String, expectedPropertyName: String?) {
    configureByText("ResolveLocallyInsideComponent.vue", text)
    val reference = getReferenceAtCaretPosition()
    assertNotNull(reference)
    val target = reference!!.resolve()
    if (expectedPropertyName == null) {
      assertNull(target)
    }
    else {
      val property = if (target is JSImplicitElement) target.parent else target
      assertInstanceOf(JSProperty::class.java, property)
      assertEquals(expectedPropertyName, (property as JSProperty).name)
    }
  }

  @Test
  fun testIntoVForVar() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("IntoVForVar.vue", """
<template>
  <ul>
    <li v-for="item in items">
      {{ <caret>item.message }}
    </li>
  </ul>
</template>
""")
      val reference = getReferenceAtCaretPosition()
      assertNotNull(reference)
      val variable = reference!!.resolve()
      assertNotNull(variable)
      assertInstanceOf(VueJSVForExpression::class.java, variable!!.parent.parent)
    }
  }

  @Test
  fun testVForDetailsResolve() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("IntoVForDetailsResolve.vue", """
<template>
  <ul>
    <li v-for="item in items">
      {{ item.<caret>message }}
    </li>
  </ul>
</template>
<script>
  export default {
    name: 'v-for-test',
    data: {
      items: [
        { message: 'Foo' }
      ]
    }
  }
</script>
""")
      val reference = getReferenceAtCaretPosition()
      assertNotNull(reference)
      val part = reference!!.resolve()
      assertNotNull(part)
      assertInstanceOf(JSProperty::class.java, part)
      assertInstanceOf(JSObjectLiteralExpression::class.java, part!!.parent)
    }
  }

  @Test
  fun testVForIteratedExpressionResolve() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("VForIteratedExpressionResolve.vue", """
<template>
  <ul>
    <li v-for="item in <caret>items">
      {{ item.message }}
    </li>
  </ul>
</template>
<script>
  export default {
    name: 'v-for-test',
    data: {
      items: [
        { message: 'Foo' }
      ]
    }
  }
</script>
""")
      val reference = getReferenceAtCaretPosition()
      assertNotNull(reference)
      val part = reference!!.resolve()?.let { if (it is JSImplicitElement) it.context else it }
      assertNotNull(part)
      assertInstanceOf(JSProperty::class.java, part)
      assertInstanceOf(JSObjectLiteralExpression::class.java, part!!.parent)
    }
  }

  @Test
  fun testIntoVForVarInPug() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("IntoVForVarInPug.vue", """
<template lang="pug">
  ul
    li(v-for="item in items") {{ <caret>item.message }}
</template>
""")
      val reference = getReferenceAtCaretPosition()
      assertNotNull(reference)
      val variable = reference!!.resolve()
      assertNotNull(variable)
      assertInstanceOf(VueJSVForExpression::class.java, variable!!.parent.parent)
    }
  }

  @Test
  fun testVForDetailsResolveInPug() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("IntoVForDetailsResolveInPug.vue", """
<template lang="pug">
  ul
    li(v-for="item in items") {{ item.<caret>message }}
</template>
<script>
  export default {
    name: 'v-for-test',
    data: {
      items: [
        { message: 'Foo' }
      ]
    }
  }
</script>
""")
      val reference = getReferenceAtCaretPosition()
      assertNotNull(reference)
      val part = reference!!.resolve()
      assertNotNull(part)
      assertInstanceOf(JSProperty::class.java, part)
      assertInstanceOf(JSObjectLiteralExpression::class.java, part!!.parent)
    }
  }

  @Test
  fun testVForIteratedExpressionResolveInPug() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("VForIteratedExpressionResolveInPug.vue", """
<template lang="pug">
  ul
    li(v-for="item in <caret>itemsPP") {{ item.message }}
</template>
<script>
  export default {
    name: 'v-for-test',
    data: {
      itemsPP: [
        { message: 'Foo' }
      ]
    }
  }
</script>
""")
      val reference = getReferenceAtCaretPosition()
      assertNotNull(reference)
      val part = reference!!.resolve()?.let { if (it is JSImplicitElement) it.context else it }
      assertNotNull(part)
      assertInstanceOf(JSProperty::class.java, part)
      assertInstanceOf(JSObjectLiteralExpression::class.java, part!!.parent)
    }
  }

  @Test
  fun testIntoVForVarInHtml() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("IntoVForVarInHtml.html", """
<html>
  <ul>
    <li v-for="itemHtml in itemsHtml">
      {{ <caret>itemHtml.message }}
    </li>
  </ul>
</html>
""")
      val reference = getReferenceAtCaretPosition()
      assertNotNull(reference)
      val variable = reference!!.resolve()
      assertNotNull(variable)
      assertInstanceOf(VueJSVForExpression::class.java, variable!!.parent.parent)
    }
  }

  @Test
  fun testKeyIntoForResolve() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("KeyIntoForResolve.vue", """
<template>
  <li v-for="(item1, index1) of items1" :key="<caret>item1" v-if="item1 > 0">
    {{ parentMessage1 }} - {{ index1 }} - {{ item1.message1 }}
  </li>
</template>
<script>
  export default {
    data: {
      parentMessage1: 'Parent',
      items1: [
        { message1: 'Foo' },
        { message1: 'Bar' }
      ]
    }
  }
</script>
""")
      val reference = getReferenceAtCaretPosition()
      assertNotNull(reference)
      val variable = reference!!.resolve()
      assertNotNull(variable)
      assertInstanceOf(JSVarStatement::class.java, variable!!.parent)
      assertInstanceOf(JSParenthesizedExpression::class.java, variable.parent.parent)
      assertInstanceOf(VueJSVForExpression::class.java, variable.parent.parent.parent)
    }
  }

  @Test
  fun testVIfIntoForResolve() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("VIfIntoForResolve.vue", """
<template>
  <li v-for="(item1, index1) in items1" :key="item1" v-if="<caret>item1 > 0">
    {{ parentMessage1 }} - {{ index1 }} - {{ item1.message1 }}
  </li>
</template>
<script>
  export default {
    data: {
      parentMessage1: 'Parent',
      items1: [
        { message1: 'Foo' },
        { message1: 'Bar' }
      ]
    }
  }
</script>
""")
      val reference = getReferenceAtCaretPosition()
      assertNotNull(reference)
      val variable = reference!!.resolve()
      assertNotNull(variable)
      assertInstanceOf(JSVarStatement::class.java, variable!!.parent)
      assertInstanceOf(JSParenthesizedExpression::class.java, variable.parent.parent)
      assertInstanceOf(VueJSVForExpression::class.java, variable.parent.parent.parent)
    }
  }

  @Test
  fun testKeyIntoForResolveHtml() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("KeyIntoForResolveHtml.html", """
<html>
  <li id="id123" v-for="(item1, index1) in items1" :key="<caret>item1" v-if="item1 > 0">
    {{ parentMessage1 }} - {{ index1 }} - {{ item1.message1 }}
  </li>
</html>
""")
      val reference = getReferenceAtCaretPosition()
      assertNotNull(reference)
      val variable = reference!!.resolve()
      assertNotNull(variable)
      assertInstanceOf(JSVarStatement::class.java, variable!!.parent)
      assertInstanceOf(JSParenthesizedExpression::class.java, variable.parent.parent)
      assertInstanceOf(VueJSVForExpression::class.java, variable.parent.parent.parent)
    }
  }

  @Test
  fun testResolveByMountedVueInstanceInData() {
    doGotoDeclarationInternalTest(
      fromSignature = "<caret>messageToFind",
      declarationSignature = "<caret>messageToFind: 'Parent'",
      expectedFileName = "ResolveByMountedVueInstanceInData.js",
      "ResolveByMountedVueInstanceInData.js" to """
new Vue({
  el: '#ResolveByMountedVueInstanceInData',
  data: {
    messageToFind: 'Parent'
  }
})
""",
      "ResolveByMountedVueInstanceInData.html" to """
<!DOCTYPE html>
<html lang="en">
<body>
<ul id="ResolveByMountedVueInstanceInData">
  {{ <caret>messageToFind }}
</ul>
</body>
</html>
""",
    )
  }

  @Test
  fun testResolveByMountedVueInstanceInProps() {
    doGotoDeclarationInternalTest(
      fromSignature = "<caret>compProp",
      declarationSignature = "props: ['<caret>compProp']",
      expectedFileName = "ResolveByMountedVueInstanceInProps.js",
      "ResolveByMountedVueInstanceInProps.js" to """
new Vue({
  el: '#ResolveByMountedVueInstanceInProps',
  props: ['compProp']
})
""",
      "ResolveByMountedVueInstanceInProps.html" to """
<!DOCTYPE html>
<html lang="en">
<body>
<ul id="ResolveByMountedVueInstanceInProps">
  {{ <caret>compProp }}
</ul>
</body>
</html>
""",
    )
  }

  @Test
  fun testResolveVForIterableByMountedVueInstance() {
    doGotoDeclarationInternalTest(
      fromSignature = "<caret>mountedItems",
      declarationSignature = "<caret>mountedItems: [",
      expectedFileName = "ResolveVForIterableByMountedVueInstance.js",
      "ResolveVForIterableByMountedVueInstance.js" to """
new Vue({
  el: '#ResolveVForIterableByMountedVueInstance',
  data: {
    parentMessage: 'Parent',
    mountedItems: [
      { message2233: 'Foo' },
      { message2233: 'Bar' }
    ]
  }
})
""",
      "ResolveVForIterableByMountedVueInstance.html" to """
<!DOCTYPE html>
<html lang="en">
<body>
<ul id="ResolveVForIterableByMountedVueInstance">
  <li v-for="(item, index) in <caret>mountedItems">
    {{parentMessage }} - {{ index }} - {{item.message2233 }}
  </li>
</ul>
</body>
</html>
""",
    )
  }

  @Test
  fun testKeyIntoForResolvePug() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("KeyIntoForResolvePug.vue", """
<template lang="pug">
  ul
    li(id="id123" v-for="(item123, index1) in items1", :key="<caret>item123") {{ parentMessage1 }}
</template>
""")
      val reference = getReferenceAtCaretPosition()
      assertNotNull(reference)
      val variable = reference!!.resolve()
      assertNotNull(variable)
      assertInstanceOf(JSVarStatement::class.java, variable!!.parent)
      assertInstanceOf(JSParenthesizedExpression::class.java, variable.parent.parent)
      assertInstanceOf(VueJSVForExpression::class.java, variable.parent.parent.parent)
    }
  }

  @Test
  fun testResolveForRenamedGlobalComponent() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("libComponent.vue", """
<template>text here</template>
<script>
  export default {
    name: 'libComponent',
    props: ['libComponentProp']
  }
</script>
""")
      configureByText("main.js", """
import LibComponent from "./libComponent"
Vue.component('renamed-component', LibComponent)
""")
      configureByText("CompleteWithoutImportForRenamedGlobalComponent.vue", """
<template>
<renamed-component <caret>lib-component-prop=1></renamed-component>
</template>
<script>
export default {
}
</script>
""")

      val literal = polySymbolSourceAtCaret()
      assertInstanceOf(JSLiteralExpression::class.java, literal)
      assertEquals("'libComponentProp'", literal!!.text)
      assertInstanceOf(JSArrayLiteralExpression::class.java, literal.parent)
      assertEquals("props", (literal.parent.parent as JSProperty).name)
    }
  }

  @Test
  fun testLocalQualifiedNameOfGlobalComponent() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("LocalQualifiedNameOfGlobalComponent.js", """
      let CompDef = {
        props: {
          kuku: {}
        }
      };

      Vue.component('complex-ref', CompDef);
    """.trimIndent())
      configureByText("LocalQualifiedNameOfGlobalComponent.vue", """
      <template>
        <complex-ref <caret>kuku="e23"></complex-ref>
      </template>
    """.trimIndent())

      val property = polySymbolSourceAtCaret()
      assertInstanceOf(JSProperty::class.java, property)
      assertEquals("kuku", (property as JSProperty).name)
      assertInstanceOf(JSProperty::class.java, property.parent.parent)
      assertEquals("props", (property.parent.parent as JSProperty).name)
    }
  }

  @Test
  fun testResolveVueRouterComponents() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByFile("vue-router.js")
      configureByText("ResolveVueRouterComponents.vue", """
      <template>
        <router-link <caret>to="/post"></router-link>
      </template>
    """.trimIndent())

      val property = polySymbolSourceAtCaret()
      assertInstanceOf(JSProperty::class.java, property)
      assertEquals("to", (property as JSProperty).name)
      assertInstanceOf(JSProperty::class.java, property.parent.parent)
      assertEquals("props", (property.parent.parent as JSProperty).name)
    }
  }

  @Test
  fun testResolveIntoGlobalComponentInLocalVar() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("ResolveIntoGlobalComponentInLocalVarComponent.js", """
(function(a, b, c) {/* ... */}
(
  a,b,
  function() {
      let CompDefIFFE = {
        props: {
          from: {}
        }
      };

      function install() {
        Vue.component('iffe-comp', CompDefIFFE);
      }
  }
))
""")
      configureByText("ResolveIntoGlobalComponentInLocalVarComponent.vue", """
      <template>
        <iffe-comp <caret>from="e23"></complex-ref>
      </template>
""")

      val property = polySymbolSourceAtCaret()
      assertNotNull(property)
      assertInstanceOf(JSProperty::class.java, property)
      assertEquals("from", (property as JSProperty).name)
      assertInstanceOf(JSProperty::class.java, property.parent.parent)
      assertEquals("props", (property.parent.parent as JSProperty).name)
    }
  }

  @Test
  fun testGlobalComponentNameInReference() {
    doGotoDeclarationInternalTest(
      fromSignature = "<<caret>wise-comp-alias",
      declarationSignature = "export default <caret>{ name:",
      expectedFileName = "WiseComp.vue",
      "WiseComp.vue" to """
<script>export default { name: 'wise-comp', props: {} }</script>
""",
      "register.es6" to """
import WiseComp from 'WiseComp'
const alias = 'wise-comp-alias'
Vue.component(alias, WiseComp)
""",
      "use.vue" to """
<template><<caret>wise-comp-alias</template>
""",
    )
  }

  @Test
  fun testGlobalComponentLiteral() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("index.js", """
Vue.component('global-comp-literal', {
  props: {
    insideGlobalCompLiteral: {}
  }
});
""")
      configureByText("GlobalComponentLiteral.vue", """
<template>
  <global-comp-literal <caret>inside-global-comp-literal=222></global-comp-literal>
</template>
""")
      val property = polySymbolSourceAtCaret()
      assertInstanceOf(JSProperty::class.java, property)
      assertEquals("insideGlobalCompLiteral", (property as JSProperty).name)
      assertInstanceOf(JSProperty::class.java, property.parent.parent)
      assertEquals("props", (property.parent.parent as JSProperty).name)
    }
  }

  @Test
  fun testLocalPropsInArrayInCompAttrsAndWithKebabCaseAlso() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("LocalPropsInArrayInCompAttrsAndWithKebabCaseAlso.vue",
                      """
<template>
    <div id="app">
        <camelCase <caret>one-two="test" three-four=1></camelCase>
    </div>
</template>
<script>
    export default {
      name: 'camelCase',
      props: ['oneTwo']
    }
</script>
""")
      val literal = polySymbolSourceAtCaret()
      assertInstanceOf(JSLiteralExpression::class.java, literal)
      assertEquals("oneTwo", (literal as JSLiteralExpression).stringValue)
      assertInstanceOf(JSArrayLiteralExpression::class.java, literal.parent)
    }
  }

  @Test
  fun testLocalPropsInArrayInCompAttrsRef() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("LocalPropsInArrayInCompAttrsRef.vue",
                      """
<template>
    <div id="app">
        <camelCase <caret>one-two="test" three-four=1></camelCase>
    </div>
</template>
<script>
const props = ['oneTwo']
    export default {
      name: 'camelCase',
      props: props
    }
</script>
""")
      val literal = polySymbolSourceAtCaret()
      assertNotNull(literal)
      assertInstanceOf(JSLiteralExpression::class.java, literal)
      assertEquals("oneTwo", (literal as JSLiteralExpression).stringValue)
      assertInstanceOf(JSArrayLiteralExpression::class.java, literal.parent)
    }
  }

  @Test
  fun testImportedComponentPropsInCompAttrsAsArray() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("compUI.vue", """
<script>
    export default {
        name: 'compUI',
        props: ['seeMe']
    }
</script>
""")
      configureByText("ImportedComponentPropsAsArray.vue", """
<template>
    <div id="app">
        <comp-u-i <caret>see-me="12345" butNotThis="112"></comp-u-i>
    </div>
</template>
<script>
    import CompUI from 'compUI.vue'
    export default {
      components: {CompUI}
    }
</script>
""")
      val literal = polySymbolSourceAtCaret()
      assertInstanceOf(JSLiteralExpression::class.java, literal)
      assertEquals("seeMe", (literal as JSLiteralExpression).stringValue)
      assertEquals("compUI.vue", literal.containingFile.name)
      assertInstanceOf(JSArrayLiteralExpression::class.java, literal.parent)
    }
  }

  @Test
  fun testImportedComponentPropsInCompAttrsObjectRef() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("compUI.vue", """
<script>
const props = {seeMe: {}}
    export default {
        name: 'compUI',
        props: props
    }
</script>
""")
      configureByText("ImportedComponentPropsAsObjectRef.vue", """
<template>
    <div id="app">
        <comp-u-i <caret>see-me="12345" ></comp-u-i>
    </div>
</template>
<script>
    import CompUI from 'compUI.vue'
    export default {
      components: {CompUI}
    }
</script>
""")
      val property = polySymbolSourceAtCaret()
      assertNotNull(property)
      assertInstanceOf(JSProperty::class.java, property)
      assertEquals("seeMe", (property as JSProperty).name)
      assertEquals("compUI.vue", property.containingFile.name)
    }
  }

  @Test
  fun testImportedComponentPropsInCompAttrsAsObject() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("compUI.vue", """
<script>
    export default {
        name: 'compUI',
        props: {
          seeMe: {}
        }
    }
</script>
""")
      configureByText("ImportedComponentPropsAsObject.vue", """
<template>
    <div id="app">
        <comp-u-i <caret>see-me="12345" butNotThis="112"></comp-u-i>
    </div>
</template>
<script>
    import CompUI from 'compUI.vue'
    export default {
      components: {CompUI}
    }
</script>
""")
      val property = polySymbolSourceAtCaret()
      assertNotNull(property)
      assertInstanceOf(JSProperty::class.java, property)
      assertInstanceOf(JSProperty::class.java, property!!.parent.parent)
      assertEquals("props", (property.parent.parent as JSProperty).name)
      assertEquals("seeMe", (property as JSProperty).name)
      assertEquals("compUI.vue", property.containingFile.name)
    }
  }

  @Test
  fun testResolveMixinProp() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("MixinWithProp.vue", """
<script>
    export default {
        props: {
            mixinProp:  {
                type: String
            }
        },
        methods: {
            helloFromMixin: function () {
                console.log('hello from mixin!')
            }
        }
    }
</script>
""")
      configureByText("CompWithMixin.vue", """
<template>
    <div>
        <div>{{ mixinProp }}</div>
    </div>
</template>
<script>
    import Mixin from "./MixinWithProp"

    export default {
        mixins: [Mixin]
    }
</script>
""")
      configureByText("ParentComp.vue", """
<template>
  <comp-with-mixin <caret>mixin-prop=123>1</comp-with-mixin>
</template>
<script>
  import CompWithMixin from './CompWithMixin'
  export default {
    components: { CompWithMixin }
  }
</script>
""")

      val property = polySymbolSourceAtCaret()
      assertInstanceOf(JSProperty::class.java, property)
      assertEquals("mixinProp", (property as JSProperty).name)
      assertInstanceOf(JSProperty::class.java, property.parent.parent)
      assertEquals("props", (property.parent.parent as JSProperty).name)
      assertEquals("MixinWithProp.vue", property.containingFile.name)
    }
  }

  @Test
  fun testTwoExternalMixins() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("FirstMixin.vue", """
<script>
  export default {
    props: ['firstMixinProp']
  }
</script>
""")
      configureByText("SecondMixin.vue", """
<script>
  export default {
    props: ['secondMixinProp']
  }
</script>
""")
      configureByText("CompWithTwoMixins.vue", """
<template>
  <comp-with-two-mixins <caret>first-mixin-prop=1 second-mixin-prop=2 />
</template>
<script>
  import FirstMixin from './FirstMixin';
  import SecondMixin from './SecondMixin';

  export default {
    name: 'CompWithTwoMixins',
    mixins: [FirstMixin, SecondMixin]
  }
</script>
""")
      val checkResolve = { propName: String, file: String ->
        val literal = polySymbolSourceAtCaret()
        assertInstanceOf(JSLiteralExpression::class.java, literal)
        assertEquals(propName, (literal as JSLiteralExpression).stringValue)
        assertInstanceOf(JSProperty::class.java, literal.parent.parent)
        assertEquals("props", (literal.parent.parent as JSProperty).name)
        assertEquals(file, literal.containingFile.name)
      }
      checkResolve("firstMixinProp", "FirstMixin.vue")

      val attribute = findElementByText("second-mixin-prop", XmlAttribute::class.java)
      assertNotNull(attribute)
      editor.caretModel.moveToOffset(attribute.textOffset)
      checkResolve("secondMixinProp", "SecondMixin.vue")
    }
  }

  @Test
  fun testResolveIntoLocalMixin() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("ResolveIntoLocalMixin.vue", """
<template>
    <local-mixin <caret>local-mixin-prop="1" local-prop="1"></local-mixin>
</template>

<script>
    let LocalMixin = {
        props: {
            localMixinProp: {
                required: true
            }
        }
    };

    export default {
        name: "local-mixin",
        mixins: [LocalMixin],
        props: {
            localProp: {}
        }
    }
</script>
""")

      doTestResolveIntoProperty("localMixinProp")
    }
  }

  @Test
  fun testResolveInMixinLiteral() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("ResolveInMixinLiteral.vue", """
<template>
    <local-mixin <caret>prop-in-mixin-literal="11" local-prop="1"></local-mixin>
</template>

<script>
    export default {
        name: "local-mixin",
        mixins: [{
            props: {
                propInMixinLiteral: {}
            }
        }],
        props: {
            localProp: {}
        }
    }
</script>
""")

      doTestResolveIntoProperty("propInMixinLiteral")
    }
  }

  private fun CodeInsightTestFixture.doTestResolveIntoProperty(name: String) {
    val property = polySymbolSourceAtCaret()
    assertInstanceOf(JSProperty::class.java, property)
    assertEquals(name, (property as JSProperty).name)
    assertInstanceOf(JSProperty::class.java, property.parent.parent)
    assertEquals("props", (property.parent.parent as JSProperty).name)
  }

  @Test
  fun testResolveIntoGlobalMixin1() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("GlobalMixins.js", globalMixinText())
      configureByText("ResolveIntoGlobalMixin1.vue", """
<template>
    <local-comp <caret>hi2dden="found" interesting-prop="777"</local-comp>
</template>

<script>
    export default {
        name: "local-comp"
    }
</script>
""")
      doTestResolveIntoProperty("hi2dden")
    }
  }

  @Test
  fun testResolveIntoGlobalMixin2() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("GlobalMixins.js", globalMixinText())
      configureByText("ResolveIntoGlobalMixin2.vue", """
<template>
    <local-comp hi2dden="found" <caret>interesting-prop="777"</local-comp>
</template>

<script>
    export default {
        name: "local-comp"
    }
</script>
""")
      doTestResolveIntoProperty("interestingProp")
    }
  }

  @Test
  fun testTypeScriptResolve() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("TypeScriptResolve.vue", """
<script lang="ts"><caret>encodeURI('a')</script>
""")
      val reference = getReferenceAtCaretPosition()
      assertNotNull(reference)
      val function = reference!!.resolve()
      assertNotNull(function)
      assertInstanceOf(TypeScriptFunction::class.java, function)
      assertEquals("lib.es5.d.ts", function!!.containingFile.name)
    }
  }

  @Test
  fun testECMA5Resolve() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("TypeScriptResolve.vue", """
<script><caret>encodeURI('a')</script>
""")
      val reference = getReferenceAtCaretPosition()
      assertNotNull(reference)
      val function = reference!!.resolve()
      assertNotNull(function)
      assertInstanceOf(TypeScriptFunction::class.java, function)
      assertEquals("lib.es5.d.ts", function!!.containingFile.name)
    }
  }

  @Test
  fun testVBindResolve() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("VBindCommonResolve.vue", """
<template>
    <for-v-bind :<caret>test-prop.camel="1"></for-v-bind>
</template>
<script>
    export default {
        name: "for-v-bind",
        props: {
            testProp: {}
        }
    }
</script>
""")
      doTestResolveIntoProperty("testProp")
    }
  }

  @Test
  fun testResolveGlobalCustomDirective() {
    vue.doConfiguredTest(
      configureFileName = "CustomDirectives.vue",
      dirName = "../common/customDirectives",
      dir = true,
    ) {
      val attribute = findElementByText("v-focus", XmlAttribute::class.java)
      assertNotNull(attribute)
      editor.caretModel.moveToOffset(attribute.textOffset + 2)

      val callExpression = polySymbolSourceAtCaret()
      assertNotNull(callExpression)
      // unstub for test
      assertNotNull(callExpression!!.text)
      assertEquals("focus", ((callExpression as JSCallExpression).arguments[0] as JSLiteralExpression).stringValue)
      assertEquals("CustomDirectives.js", callExpression.containingFile.name)
    }
  }

  @Test
  fun testResolveLocalCustomDirective() {
    vue.doConfiguredTest(
      configureFileName = "CustomDirectives.vue",
      dirName = "../common/customDirectives",
      dir = true,
    ) {
      sequenceOf(
        Triple("v-local-directive", "localDirective", "CustomDirectives.vue"),
        Triple("v-some-other-directive", "someOtherDirective", "CustomDirectives.vue"),
        Triple("v-click-outside", "click-outside", "CustomDirectives.js"),
        Triple("v-imported-directive", "importedDirective", "importedDirective.js"),
      ).forEach {
        val attribute = findElementByText(it.first, XmlAttribute::class.java)
        assertNotNull(attribute)
        editor.caretModel.moveToOffset(attribute.textOffset + 2)
        doTestResolveIntoDirective(it.second, it.third)
      }
    }
  }

  @Test
  fun testResolveLocalCustomDirectiveLinkedFiles() {
    vue.doConfiguredTest(
      configureFileName = "CustomDirectives.html",
      dirName = "../common/customDirectivesLinkedFiles",
      dir = true,
    ) {
      sequenceOf(
        Triple("v-local-directive", "localDirective", "CustomDirectives.js"),
        Triple("v-some-other-directive", "someOtherDirective", "CustomDirectives.js"),
        Triple("v-click-outside", "click-outside", "GlobalCustomDirectives.js"),
        Triple("v-imported-directive", "importedDirective", "importedDirective.js"),
      ).forEach {
        val attribute = findElementByText(it.first, XmlAttribute::class.java)
        assertNotNull(attribute)
        editor.caretModel.moveToOffset(attribute.textOffset + 2)
        doTestResolveIntoDirective(it.second, it.third)
      }
    }
  }

  private fun CodeInsightTestFixture.doTestResolveIntoDirective(directive: String, fileName: String) {
    val property = polySymbolSourceAtCaret()
    assertNotNull(property, directive)
    when (property) {
      is JSProperty -> {
        assertEquals(directive, property.name, directive)
        assertEquals(fileName, property.containingFile.name, directive)
      }
      is JSCallExpression -> {
        assertNotNull(property.text, directive)
        assertEquals(directive, (property.arguments[0] as JSLiteralExpression).stringValue, directive)
        assertEquals(fileName, property.containingFile.name, directive)
      }
      is JSObjectLiteralExpression -> {
        assertNotNull(property.text, directive)
        assertEquals(fileName, property.containingFile.name, directive)
      }
      else -> assertTrue(false, "$directive class: ${property?.javaClass?.name}")
    }
  }

  @Test
  fun testResolveIntoVueDefinitions() {
    vue.doConfiguredTest(
      VUE_2_5_3,
      configureFile = false,
    ) {
      configureByText("ResolveIntoVueDefinitions.vue", """
<script>
  export default {
    <caret>mixins: []
  }
</script>
""")
      val reference = getReferenceAtCaretPosition()
      assertNotNull(reference)
      val target = reference!!.resolve()
      assertNotNull(target)
      assertEquals("options.d.ts", target!!.containingFile.name)
      assertInstanceOf(TypeScriptPropertySignature::class.java, target)
    }
  }

  @Test
  fun testResolveElementUiComponent() {
    vue.doConfiguredTest(
      VueTestModule.ELEMENT_UI_2_0_5,
      configureFile = false,
    ) {
      sequenceOf(
        Triple("el-col", "ElCol", "col.js"),
        Triple("el-button", "ElButton", "button.vue"),
        Triple("el-button-group", "ElButtonGroup", "button-group.vue")
      ).forEach {
        configureByText("ResolveElementUiComponent.vue", "<template><<caret>${it.first}></${it.first}></template>")
        doResolveIntoLibraryComponent(it.second, it.third)
      }
    }
  }

  @Test
  fun testResolveMintUiComponent() {
    vue.doConfiguredTest(
      VUE_2_5_3,
      VueTestModule.MINT_UI_2_2_3,
      configureFile = false,
    ) {
      sequenceOf(
        Triple("mt-field", "mt-field", "field.vue"),
        Triple("mt-swipe", "mt-swipe", "swipe.vue"),
        Triple("mt-swipe-item", "mt-swipe-item", "swipe-item.vue")
      ).forEach {
        configureByText("ResolveMintUiComponent.vue", "<template><<caret>${it.first}></${it.first}></template>")
        doResolveIntoLibraryComponent(it.second, it.third)
      }
    }
  }

  @Test
  fun testElementUiDatePickerLikeComponent() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("date-picker.js", """
export default {
    name: 'ElDatePicker',
    mixins: []
}
""")
      configureByText("index.js", """
import DatePicker from './date-picker';

/* istanbul ignore next */
DatePicker.install = function install(Vue) {
  Vue.component(DatePicker.name, DatePicker);
};

export default DatePicker;
""")
      configureByText("usage.vue", """
<template>
<<caret>el-date-picker />
</template>
""")
      doResolveIntoLibraryComponent("ElDatePicker", "date-picker.js")
    }
  }

  @Test
  fun testResolveSimpleObjectMemberComponent() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("a.vue", "")
      configureByText("lib-comp.es6",
                      """
export default {
  name: 'lib-comp',
  template: '',
  render() {}
}
""")
      configureByText("lib.es6",
                      """
import LibComp from './lib-comp';
const obj = { LibComp };

Object.keys(obj).forEach(key => {
        Vue.component(key, obj[key]);
    });
""")
      configureByText("ResolveSimpleObjectMemberComponent.vue",
                      """<template><<caret>lib-comp/></template>""")
      doResolveIntoLibraryComponent("lib-comp", "lib-comp.es6")
    }
  }

  @Test
  fun testResolveAliasedObjectMemberComponent() {
    doGotoDeclarationInternalTest(
      fromSignature = "<<caret>alias/>",
      declarationSignature = "export default <caret>{\n",
      expectedFileName = "lib-comp-for-alias.es6",
      "a.vue" to "",
      "lib-comp-for-alias.es6" to """
export default {
  name: 'lib-comp',
  template: '',
  render() {}
}
""",
      "libAlias.es6" to """
import Alias from './lib-comp-for-alias';
const obj = { Alias };

Object.keys(obj).forEach(key => {
        Vue.component(key, obj[key]);
    });
""",
      "ResolveAliasedObjectMemberComponent.vue" to """<template><<caret>alias/></template>""",
    )
  }

  @Test
  fun testResolveObjectWithSpreadComponent() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("a.vue", "")
      configureByText("lib-spread.es6",
                      """
export default {
  name: 'lib-spread',
  template: '',
  render() {}
}
""")
      configureByText("lib-register-spread.es6",
                      """
import LibSpread from './lib-spread';
const obj = { LibSpread };
const other = {...obj};

Object.keys(other).forEach(key => {
        Vue.component(key, other[key]);
    });
""")
      configureByText("ResolveObjectWithSpreadComponent.vue",
                      """<template><<caret>lib-spread/></template>""")
      doResolveIntoLibraryComponent("lib-spread", "lib-spread.es6")
    }
  }

  @Test
  fun testResolveObjectWithSpreadComponentAliased() {
    doGotoDeclarationInternalTest(
      fromSignature = "<<caret>lib-spread-alias",
      declarationSignature = "export default <caret>{\n",
      expectedFileName = "lib-spread.es6",
      "a.vue" to "",
      "lib-spread.es6" to """
export default {
  name: 'lib-spread',
  template: '',
  render() {}
}
""",
      "lib-register-spread.es6" to """
import LibSpreadAlias from './lib-spread';
const obj = { LibSpreadAlias };
const other = {...obj};

Object.keys(other).forEach(key => {
        Vue.component(key, other[key]);
    });
""",
      "ResolveObjectWithSpreadComponentAliased.vue" to
        """<template><<caret>lib-spread-alias/></template>""",
    )
  }

  @Test
  fun testResolveObjectWithSpreadLiteralComponent() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("a.vue", "")
      configureByText("lib-spread.es6",
                      """
export default {
  name: 'lib-spread',
  template: '',
  render() {}
}
""")
      configureByText("lib-register-spread.es6",
                      """
import LibSpread from './lib-spread';
const other = {...{ LibSpread }};

Object.keys(other).forEach(key => {
        Vue.component(key, other[key]);
    });
""")
      configureByText("ResolveObjectWithSpreadLiteralComponent.vue",
                      """<template><<caret>lib-spread/></template>""")
      doResolveIntoLibraryComponent("lib-spread", "lib-spread.es6")
    }
  }

  @Test
  fun testResolveWithExplicitForInComponentsBindingEs6() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("a.vue", "")
      configureByText("CompForForIn.es6",
                      """export default {
name: 'compForForIn',
template: '',
render() {}""")
      configureByText("register.es6", """
import CompForForIn from './CompForForIn';

      const components = {
        CompForForIn
      }

components.install = (Vue, options = {}) => {
    for (const componentName in components) {
        const component = components[componentName]

        if (component && componentName !== 'install') {
            Vue.component(component.name, component)
        }
    }
}
""")
      configureByText("ResolveWithExplicitForInComponentsBinding.vue",
                      """<template><<caret>CompForForIn/></template>""")
      doResolveIntoLibraryComponent("compForForIn", "CompForForIn.es6")
    }
  }

  @Test
  fun testResolveWithExplicitForInComponentsBinding() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("a.vue", "")
      configureByText("CompForForIn.vue",
                      """<script>export default {
name: 'compForForIn',
template: '',
render() {}</script>""")
      configureByText("register.es6", """
import CompForForIn from './CompForForIn';

      const components = {
        CompForForIn
      }

components.install = (Vue, options = {}) => {
    for (const componentName in components) {
        const component = components[componentName]

        if (component && componentName !== 'install') {
            Vue.component(component.name, component)
        }
    }
}
""")
      configureByText("ResolveWithExplicitForInComponentsBinding.vue",
                      """<template><<caret>CompForForIn/></template>""")
      doResolveIntoLibraryComponent("compForForIn", "CompForForIn.vue")
    }
  }

  @Test
  fun testResolveWithClassComponent() {
    vue.doConfiguredTest(
      additionalDependencies = mapOf("vue-property-decorator" to "*"),
      configureFile = false,
    ) {
      createTwoClassComponents(vue.fixture)
      configureByText("ResolveWithClassComponent.vue",
                      """
<template>
  <<caret>ShortVue/>
  <LongComponent/>
</template>
<script>
import { Component, Vue } from 'vue-property-decorator';
import ShortComponent from './ShortComponent';
import LongComponent from './LongComponent';

@Component({
  components: {
    shortVue: ShortComponent,
    LongComponent
  }
})
export default class UsageComponent extends Vue {
}
</script>
""")

      checkGotoDeclaration(
        fromSignature = "<Short<caret>Vue",
        declarationSignature = "default class <caret>ShortComponent",
        expectedFileName = "ShortComponent.vue",
      )
    }
  }

  @Test
  fun testResolveWithClassComponentTs() {
    vue.doConfiguredTest(
      additionalDependencies = mapOf("vue-property-decorator" to "*"),
      configureFile = false,
    ) {
      createTwoClassComponents(vue.fixture, true)
      configureByText("ResolveWithClassComponentTs.vue",
                      """
<template>
  <ShortVue/>
  <<caret>LongComponent/>
</template>
<script lang="ts">
import { Component, Vue } from 'vue-property-decorator';
import ShortComponent from './ShortComponent';
import LongComponent from './LongComponent';

@Component({
  components: {
    shortVue: ShortComponent,
    LongComponent
  }
})
export default class UsageComponent extends Vue {
}
</script>
""")
      val target = resolveToPolySymbolSource("<<caret>LongComponent/>")
      assertEquals("ResolveWithClassComponentTs.vue", target.containingFile.name)
      assertInstanceOf(JSProperty::class.java, target)
      checkGotoDeclaration(
        fromSignature = "<<caret>LongComponent/>",
        declarationSignature = "export default class <caret>LongComponent",
        expectedFileName = "LongComponent.vue",
      )
    }
  }

  @Test
  fun testLocalComponentsExtendsResolve() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      createLocalComponentsExtendsData(vue.fixture, false)
      XmlTagNameSynchronizer.getInstance(project).waitForSynchronizersCreation()
      type("prop-from-a=\"\"")
      editor.caretModel.moveToOffset(editor.caretModel.offset - 5)
      doTestResolveIntoProperty("propFromA")
    }
  }

  private fun CodeInsightTestFixture.doResolveIntoLibraryComponent(compName: String, fileName: String) {
    val target = polySymbolSourceAtCaret()
    assertEquals(fileName, target!!.containingFile.name)
    assertInstanceOf(JSProperty::class.java, target.parent)
    assertEquals(compName, StringUtil.unquoteString((target.parent as JSProperty).value!!.text))
  }

  @Test
  fun testResolveWithRecursiveMixins() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      defineRecursiveMixedMixins(vue.fixture)
      configureByText("ResolveWithRecursiveMixins.vue", """
        <template>
          <<caret>HiddenComponent/>
        </template>
      """)
      checkGotoDeclaration("<Hidden<caret>Component/>", "export default <caret>{", "hidden-component.vue")
      configureByText("ResolveWithRecursiveMixins2.vue", """
        <template>
          <<caret>OneMoreComponent/>
        </template>
      """)
      checkGotoDeclaration("<One<caret>MoreComponent/>", "default class <caret>Kuku extends", "OneMoreComponent.vue")
    }
  }

  @Test
  fun testCssClassInPug() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("foo.vue", "<template lang='pug'>\n" +
                                 "    .someClass\n" +
                                 "</template>\n" +
                                 "<style>\n" +
                                 "    .someClass<caret> {}\n" +
                                 "</style>")
      val usages = findUsages(elementAtCaret)
      assertEquals(2, usages.size)
    }
  }

  @Test
  fun testComponentExportDefault() {
    doGotoDeclarationInternalTest(
      fromSignature = "<Hello<caret>World",
      declarationSignature = "HelloWorld = <caret>{ name:",
      expectedFileName = "HelloWorld.vue",
      "HelloWorld.vue" to """
      <script>
        const HelloWorld = { name: 'HelloWorld' };
        export default HelloWorld;
      </script>""",
      "App.vue" to """
      <template>
        <HelloWorld<caret> msg="foo"></HelloWorld>
      </template>
      <script>
        import HelloWorld from './HelloWorld.vue';
        export default app;
        const app = { name: 'app', components: { HelloWorld } };
      </script>""",
    )
  }

  @Test
  fun testComponentModelProperty() {
    vue.doConfiguredTest(
      VUE_2_6_10,
      configureFile = false,
    ) {
      val file = configureByText("a-component.vue", """
      <script>
        export default {
          model: {
            event: "foo"
          }
        }
      </script>
    """)
      val component = VueModelManager.findEnclosingContainer(file) as VueComponent
      assertEquals(null, component.model?.prop)
      assertEquals("foo", component.model?.event)
    }
  }

  @Test
  fun testResolveToUnresolvedComponent() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("a.vue", """
       <script>
        import Foo from "foo.vue"
        export default {
          components: { Foo }
        }
      </script>
      <template><Foo></Foo></template>
    """.trimIndent())
      resolveToPolySymbolSource("<F<caret>oo>")
        .parent.text
        .let { assertEquals("{ Foo }", it) }
    }
  }

  @Test
  fun testAtComponentResolution() {
    vue.doConfiguredTest(
      VUE_2_6_10,
      additionalDependencies = mapOf("vue-property-decorator" to "*"),
      configureFile = false,
    ) {
      val file = configureByFile("at_component.vue")
      val component = VueModelManager.findEnclosingContainer(file) as VueComponent

      val getNames = { list: Collection<VueSymbol> -> list.map { it.name }.sorted() }

      assertThat(getNames(component.props)).containsOnly("bar", "foo_prop", "name", "checked")
      assertThat(getNames(component.data)).containsOnly("foo", "foo_prop", "foo_data")
      assertThat(getNames(component.computed)).containsOnly("computedBar", "computedSetter", "syncedName")
      assertThat(getNames(component.methods)).containsOnly("addToCount", "getBar", "resetCount")
      assertThat(getNames(component.emits)).containsOnly("add-to-count", "reset", "update:name")
      assertEquals("checked", component.model?.prop)
      assertEquals("change", component.model?.event)
    }
  }

  @Test
  fun testAtComponentResolutionTs() {
    vue.doConfiguredTest(
      VUE_2_6_10,
      additionalDependencies = mapOf("vue-property-decorator" to "*"),
      configureFile = false,
    ) {
      val file = configureByFile("at_component_ts.vue")
      val component = VueModelManager.findEnclosingContainer(file) as VueComponent

      val getNames = { list: Collection<VueSymbol> -> list.map { it.name }.sorted() }

      assertThat(getNames(component.props)).containsOnly("bar", "foo_prop", "name", "checked")
      assertThat(getNames(component.data)).containsOnly("foo", "foo_prop", "foo_data")
      assertThat(getNames(component.computed)).containsOnly("computedBar", "computedSetter", "syncedName")
      assertThat(getNames(component.methods)).containsOnly("addToCount", "getBar", "resetCount")
      assertThat(getNames(component.emits)).containsOnly("add-to-count", "reset", "update:name")
      assertEquals("checked", component.model?.prop)
      assertEquals("change", component.model?.event)
    }
  }

  @Test
  fun testWebTypesSource() {
    vue.doConfiguredTest(
      configureFileName = "src/App.vue",
      dirName = "web-types-source",
      dir = true,
      configurators = listOf(
        vue.UseLocalPackageJsonConfigurator(),
      ),
    ) {
      mapOf(
        Pair("<relative<caret>-module-ref-local>", "export class RelativeModuleRefLocal {\n\n}"),
        Pair("<file<caret>-offset-local>", "export class FileOffsetLocal {\n\n}"),
        Pair("<relative<caret>-module-default-local>", "export default class {\n  def: string\n}"),
        Pair("<absolute<caret>-module-ref>", "export class AbsoluteModuleRef {\n\n}"),
        Pair("<implied<caret>-module-ref>", "export class ImpliedModuleRef {\n\n}"),
        Pair("<file<caret>-offset>", "export class FileOffset {\n\n}"),
        Pair("<relative-module<caret>-default>", "export default class {\n  def: string\n}")
      )
        .forEach { testCase ->
          assertEquals(testCase.value, resolveToPolySymbolSource(testCase.key)
              .let {
                (it as? JSImplicitElement)?.context ?: it
              }.text)
        }
    }
  }

  @Test
  fun testVueDefaultSymbols() {
    vue.doConfiguredTest(
      VUE_2_5_3,
      configureFile = false,
    ) {
      configureByFile("vueDefaultSymbols.vue")
      checkGotoDeclaration("\$<caret>slots", "readonly <caret>\$slots", "vue.d.ts")
      configureFromTempProjectFile("vueDefaultSymbols.vue")
      checkGotoDeclaration("\$<caret>emit()", "<caret>\$emit(event:", "vue.d.ts")
    }
  }

  @Test
  fun testResolveVueLoaderStyleReference() {
    vue.doConfiguredTest(
      configureFileName = "App.vue",
      dirName = "resolve-vue-loader-url",
      dir = true,
      configurators = listOf(
        vue.UseLocalPackageJsonConfigurator(),
      ),
    ) {
      assertEquals("vue-multiselect.min.css", resolveReference("vue-multiselect.<caret>min.css").containingFile.name)
    }
  }

  @Test
  fun testSlotName() {
    vue.doConfiguredTest(
      configurators = listOf(
        vue.UseLocalPackageJsonConfigurator(),
      ),
      configureFile = false,
    ) {
      copyDirectoryToProject("../completion/slotNames", ".")
      copyFileToProject("slotNames/test2.vue", "test2.vue")
      configureFromTempProjectFile("test2.vue")

      for ((tag, slotName, slotDeclText) in listOf(
        Triple("script-template-vue", "scriptTemplateVue1", "<slot name=\"scriptTemplateVue1\"></slot>"),
        Triple("require-decorators", "default", "<slot></slot>"),
        Triple("x-template", "xTemplate1", "<slot name=\"xTemplate1\"></slot>"),
        Triple("export-import", "exportImport1", "<slot name=\"exportImport1\"></slot>"),
        Triple("no-script-section", "noScriptSection1", "<slot name=\"noScriptSection1\"></slot>")
      )) {
        val slotWithCaret = slotName.replaceRange(1, 1, "<caret>")
        for (signature in listOf("<$tag><template v-slot:$slotWithCaret",
                                 "<$tag><div slot=\"$slotWithCaret\"")) {
          val element = resolveToPolySymbolSource(signature)
          assertEquals(slotDeclText, element.text, signature)
        }
      }
    }
  }

  @Test
  fun testFilters() {
    vue.doConfiguredTest(
      additionalDependencies = mapOf(
        "some_lib" to "0.0.0",
      ),
      configureFileName = "App.vue",
      dir = true,
    ) {
      for ((filterName, resolvedItemText) in listOf(
        Pair("localFilter", "localFilter: function (arg1, arg2, arg3) { return true }"),
        Pair("globalFilter", "function (value) { return 12 }"),
        Pair("globalReferencedFilter", "filterDefinition = function (value) { return 42 }"),
        Pair("globalQualifiedReferencedFilter", """Vue.filter("globalQualifiedReferencedFilter", danger.filterDefinition)"""),
        Pair("appFilter", """appFilter: function (value, param) { return "" }"""),
      )) {
        val element = resolveReference("<caret>${filterName}")
        val text = if (element is JSImplicitElement) element.parent.text else element.text
        assertEquals(resolvedItemText, text, filterName)
      }
      assertUnresolvedReference("<caret>wrongFilter")
    }
  }

  @Test
  fun testImportedProps() {
    vue.doConfiguredTest(
      configureFileName = "main.vue",
      dirName = "props-import-resolve",
      dir = true,
    ) {
      val element = resolveReference("\"user<caret>Id\"")
      assertEquals("props.js", element.containingFile.name)
      assertUnresolvedReference("\"user<caret>Id2\"")
    }
  }

  @Test
  fun testMixinExtend() {
    vue.doConfiguredTest(
      VUE_2_6_10,
      configureFileName = "test.vue",
      dirName = "vue-sfc-extend-mixin",
      dir = true,
    ) {
      assertEquals("test.vue", resolveReference("\"sty<caret>le\"").containingFile.name)
      moveToOffsetBySignature("\"<caret>classes\"")
      completeBasic()
      assertThat(renderLookupItems(true, true, true)).contains("classes (tailText=' (mixin.ts)'; typeText=null; priority=101.0; bold)", "style (tailText=' (test.vue)'; typeText=null; priority=101.0; bold)")
      assertEquals("mixin.ts", resolveReference("{{ class<caret>es }}").containingFile.name)
      assertEquals("mixin.ts", resolveReference("\"class<caret>es\"").containingFile.name)
    }
  }

  @Test
  fun testTypedMixins() {
    vue.doConfiguredTest(
      VUE_2_6_10,
      configureFileName = "component.vue",
      dirName = "vue-sfc-typed-mixins",
      dir = true,
    ) {
      assertEquals("mixin.ts", resolveReference("\"show<caret>1\"").containingFile.name)
      moveToOffsetBySignature("\"show<caret>1\"")
      completeBasic()
      assertThat(renderLookupItems(true, true, true)).contains("show1 (tailText='() (test.methods, mixin.ts)'; typeText='void'; priority=101.0; bold)", "show2 (tailText='() (component.vue)'; typeText='void'; priority=101.0; bold)", "show5 (tailText='() (mixin2.ts)'; typeText='void'; priority=101.0; bold)")
      moveToOffsetBySignature("this.<caret>show2()")
      completeBasic()
      assertThat(renderLookupItems(true, true, true)).contains("show1 (tailText='() (test.methods, mixin.ts)'; typeText='void'; priority=101.0; bold)", "show2 (tailText='() (component.vue)'; typeText='void'; priority=101.0; bold)", "show5 (tailText='() (mixin2.ts)'; typeText='void'; priority=101.0; bold)")

    }
  }

  @Test
  fun testGotoDeclarationDirectives() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByFile("gotoDeclarationDirectives.vue")
      performEditorAction("GotoDeclaration")
      assertEquals(104, caretOffset)
    }
  }

  @Test
  fun testGotoDeclarationTS() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByFile("gotoDeclarationTS.vue")
      for (check in listOf("base", "watch", "computed", "methods")) {
        checkGotoDeclaration("fetch<caret>Tracks/*$check*/()", "async <caret>fetchTracks()")
      }
    }
  }

  @Test
  fun testNoScriptSection() {
    vue.doGotoDeclarationTest(
      configureFileName = "test.vue",
      dir = true,
      fromSignature = "<no-script<caret>-section>",
      declarationSignature = "<caret><template>",
      expectedFileName = "noScriptSection.vue",
    )
  }

  @Test
  fun testLazyLoaded() {
    vue.doGotoDeclarationTest(
      configureFileName = "main.vue",
      dir = true,
      fromSignature = "<Hello<caret>World",
      declarationSignature = "export default <caret>{",
      expectedFileName = "index.vue",
    )
  }

  @Test
  fun testScriptSetupTagNavigation() {
    vue.doGotoDeclarationTest(
      configureFileName = "HelloWorld.vue",
      dir = true,
      fromSignature = "<Sam<caret>ple/>",
      declarationSignature = "<caret><template>",
      expectedFileName = "Sample.vue",
    )
  }

  @Test
  fun testScriptSetupRef() {
    vue.doConfiguredTest(
      dir = true,
      configurators = listOf(
        VueTsConfigFile(
          vueCompilerOptions = VueCompilerOptions(
            inferTemplateDollarRefs = true,
          ),
        ),
      ),
    ) {
      sequenceOf(
        Pair("ref='f<caret>oo2'", "const <caret>foo2 = ref("),
        Pair("\$refs.fo<caret>o2 ", "const <caret>foo2 = ref("),
        Pair("\$refs.fo<caret>o ", "<div ref='<caret>foo'>"),
      ).forEach { (fromSignature, declarationSignature) ->
        checkGotoDeclaration(
          fromSignature = fromSignature,
          declarationSignature = declarationSignature,
        )
      }
    }
  }

  @Test
  fun testScriptSetupRefTS() {
    vue.doConfiguredTest(
      dir = true,
      configurators = listOf(
        VueTsConfigFile(
          vueCompilerOptions = VueCompilerOptions(
            inferTemplateDollarRefs = true,
          ),
        ),
      ),
    ) {
      sequenceOf(
        Pair("ref='f<caret>oo2'", "const <caret>foo2 = ref("),
        Pair("\$refs.fo<caret>o2 ", "const <caret>foo2 = ref("),
        Pair("\$refs.fo<caret>o ", "<div ref='<caret>foo'>"),
      ).forEach { (fromSignature, declarationSignature) ->
        checkGotoDeclaration(
          fromSignature = fromSignature,
          declarationSignature = declarationSignature,
        )
      }
    }
  }

  @Test
  fun testScriptSetupPropShadowing() {
    vue.doGotoDeclarationTest(
      fromSignature = "{{<caret>foo}}",
      declarationSignature = "const <caret>foo = 2",
    )
  }

  @Test
  fun testCreateApp() {
    vue.doConfiguredTest(
      dirName = "../common/createApp",
      dir = true,
      configureFile = false,
    ) {
      sequenceOf(
        Triple("<B<caret>oo>", null, null),
        Triple("<B<caret>ar>", "export default <caret>{", "foo.vue"),
        Triple("<C<caret>ar>", "<caret><template>", "TheComponent.vue"),
        Triple("v-f<caret>oo", ".directive(<caret>\"foo\"", "main.ts"),
        Triple("<NonCha<caret>in>", "(\"NonChain\", <caret>{})", "main.ts"),
        Triple("<B<caret>oo>", null, null),
        Triple("w<B<caret>ar>", null, null),
        Triple("w<C<caret>ar>", null, null),
        Triple("w<div v-f<caret>oo", null, null),
        Triple("w<NonCha<caret>in>", null, null),
      ).forEach { (signature, offset, expectedFileName) ->
        configureFromTempProjectFile("index.html")
        if (offset == null) {
          assertThat(multiResolveSymbolReference(signature)).describedAs("Expected empty for $signature").isEmpty()
        }
        else {
          checkGotoDeclaration(signature, offset, expectedFileName)
        }
      }
    }
  }

  @Test
  fun testGlobalComponentCompositionApiFromUnlinkedTemplate() {
    // WEB-55665
    vue.doConfiguredTest(
      dirName = "../common/createApp",
      dir = true,
      configureFile = false,
    ) {
      configureByText("AppUnlinked.vue", "<template>\n<Bar/>\n</template>")
      checkGotoDeclaration(
        fromSignature = "<B<caret>ar/>",
        declarationSignature = "export default <caret>{",
        expectedFileName = "foo.vue",
      )
    }
  }

  @Test
  fun testSameMixinsViaStubsAndViaPsi() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      val dir = copyDirectoryToProject("../sameMixinsViaStubsAndViaPsi", ".")
      val mixinJsFile = dir.findChild("mixin.spec.js")
      val mixinJsPsiFile = mixinJsFile?.let { PsiManager.getInstance(vue.project).findFile(mixinJsFile) }
      if (mixinJsPsiFile == null) {
        fail<Unit>("broken test data")
        return@doConfiguredTest
      }

      assertNull((mixinJsPsiFile as PsiFileImpl).treeElement)
      val mixinsViaStubs = VueModelManager.getGlobal(mixinJsPsiFile).mixins
      assertNull(mixinJsPsiFile.treeElement)
      PsiManager.getInstance(vue.project).dropPsiCaches()

      openFileInEditor(mixinJsFile)
      assertNotNull(mixinJsPsiFile.calcTreeElement())
      assertNotNull(mixinJsPsiFile.treeElement)
      val mixinsViaPsi = VueModelManager.getGlobal(mixinJsPsiFile).mixins

      assertThat(mixinsViaStubs).hasSameElementsAs(mixinsViaPsi)
    }
  }

  @Test
  fun testMixinQualifiedReference() {
    vue.doConfiguredTest(
      configureFileName = "Test.vue",
      dir = true,
    ) {
      assertEquals("clickMixin.js", resolveReference("cl<caret>icked(").containingFile.name)
    }
  }

  @Test
  fun testScriptSetupCustomEmitInObjectLiteral() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByFile("${vue.testName}.vue")
      sequenceOf(
        "@<caret>add" to "<caret>add,\n",
        "@ch<caret>ange" to "<caret>change(ctx) {\n",
        "v-on:re<caret>move" to "<caret>remove: (ctx)"
      ).forEach { (signature, offset) ->
        checkGotoDeclaration(signature, offset)
      }
    }
  }

  @Test
  fun testPropsConstructorsAndGenerics() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByFile("${vue.testName}.vue")
      sequenceOf(
        "m<caret>sg=\"You did it!\"" to "<caret>msg: {type:",
        "auto<caret>focus :value" to "<caret>autofocus: Boolean",
        "autofocus :va<caret>lue" to "<caret>value: {} as",
      ).forEach { (signature, offset) ->
        checkGotoDeclaration(signature, offset)
      }
    }
  }

  @Test
  fun testInjectLiteralLocal() {
    doGotoDeclarationInternalTest(
      fromSignature = "{{me<caret>ssage}}",
      declarationSignature = "inject: [<caret>'message']",
      expectedFileName = "InjectLiteral.vue",
      "InjectLiteral.vue" to """
      <script>
      export default {
        inject: ['message'],
      }
      </script>
      
      <template>
        {{message}}
      </template>
    """.trimIndent(),
    )
  }

  @Test
  fun testInjectPropertyLocal() {
    doGotoDeclarationInternalTest(
      fromSignature = "{{mes<caret>sage}}",
      declarationSignature = "<caret>message: {",
      expectedFileName = "InjectProperty.vue",
      "InjectProperty.vue" to """
      <script>
      export default {
        inject: {
          message: {
          }
        }
      }
      </script>
      
      <template>
        {{message}}
      </template>
    """,
    )
  }

  @Test
  fun testInjectAliasedLocal() {
    doGotoDeclarationInternalTest(
      fromSignature = "{{loc<caret>alMessage}}",
      declarationSignature = "<caret>localMessage: {",
      expectedFileName = "InjectAliased.vue",
      "InjectAliased.vue" to """
      <script>
      export default {
        inject: {
          localMessage: {
            from: 'message'
          }
        }
      }
      </script>
      
      <template>
        {{localMessage}}
      </template>
    """.trimIndent(),
    )
  }

  @Test
  fun testInjectLiteral() {
    vue.doGotoDeclarationTest(
      configureFileName = "${vue.getTestName(false)}.vue",
      dir = true,
      fromSignature = "'me<caret>ssage'",
      declarationSignature = "<caret>message: 'hello",
      expectedFileName = "Provide.vue",
    )
  }

  @Test
  fun testInjectLiteralProvidedInApp() {
    vue.doGotoDeclarationTest(
      configureFileName = "${vue.getTestName(false)}.vue",
      dir = true,
      fromSignature = "'me<caret>ssage'",
      declarationSignature = "<caret>message: 'hello",
      expectedFileName = "App.vue",
    )
  }

  @Test
  fun testInjectAlias() {
    vue.doGotoDeclarationTest(
      configureFileName = "${vue.getTestName(false)}.vue",
      dir = true,
      fromSignature = "'me<caret>ssage'",
      declarationSignature = "<caret>message: 'msg'",
      expectedFileName = "Provide.vue",
    )
  }

  @Test
  fun testInjectAliasDuplicatedName() {
    vue.doGotoDeclarationTest(
      configureFileName = "${vue.getTestName(false)}.vue",
      dir = true,
      fromSignature = "'me<caret>ssage'",
      declarationSignature = "<caret>message: 'msg'",
      expectedFileName = "Provide.vue",
    )
  }

  @Test
  fun testInjectProperty() {
    vue.doGotoDeclarationTest(
      configureFileName = "${vue.getTestName(false)}.vue",
      dir = true,
      fromSignature = "m<caret>essage",
      declarationSignature = "<caret>message: 'msg'",
      expectedFileName = "Provide.vue",
    )
  }

  @Test
  fun testInjectDeepNested() {
    vue.doGotoDeclarationTest(
      configureFileName = "${vue.getTestName(false)}.vue",
      dir = true,
      fromSignature = "'provide<caret>Deep'",
      declarationSignature = "<caret>provideDeep: 12",
      expectedFileName = "ProvideB.vue",
    )
  }

  @Test
  fun testInjectScriptSetup() {
    vue.doConfiguredTest(
      configureFileName = "${vue.getTestName(false)}.vue",
      dir = true,
    ) {
      vue.disableAstLoadingFilter()

      enableInspections(VueInspectionsProvider())
      checkGotoDeclaration(
        fromSignature = "'provided<caret>InCall'",
        declarationSignature = "provide(<caret>'providedInCall",
        expectedFileName = "Provide.vue",
      )
    }
  }

  @Test
  fun testInjectAppGlobal() {
    vue.doGotoDeclarationTest(
      configureFileName = "${vue.getTestName(false)}.vue",
      dir = true,
      fromSignature = "'global<caret>Provide'",
      declarationSignature = "app.provide(<caret>'globalProvide'",
      expectedFileName = "main.js",
    )
  }

  @Test
  fun testInjectSetup() {
    vue.doGotoDeclarationTest(
      configureFileName = "${vue.getTestName(false)}.vue",
      dir = true,
      fromSignature = "'inject<caret>Setup'",
      declarationSignature = "provide(<caret>'injectSetup'",
      expectedFileName = "Provide.vue",
    )
  }

  @Test
  fun testImportFromContextScriptScope() {
    vue.doGotoDeclarationTest(
      configureFileName = "${vue.getTestName(false)}.vue",
      dir = true,
      fromSignature = "items: IT<caret>est[]",
      declarationSignature = "export interface <caret>ITest",
      expectedFileName = "Button.vue",
    )
  }

  @Test
  fun testDefineSlots() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      configureByText("DefineSlots.vue", """
      <script setup lang="ts">
      defineSlots<{
        default: (props: { msg: string }) => any
        header?: (props: { pageTitle?: string }) => any
        footer: (props: { year?: number, dayOfWeek: number }) => any
      }>()
      
      const dynamicSlotPart = "ault";
      </script>
      
      <template>
        <div class="container">
          <header>
            <slot name="header" pageTitle="Hello!"></slot>
            <slot :name="'default'" msg="hello"></slot>
            <slot name="footer" day-of-week="2"></slot>
            <slot :name="`def${"$"}{dynamicSlotPart}`" msg="template"></slot>
          </header>
        </div>
      </template>
    """.trimIndent())
      checkGotoDeclaration("name=\"hea<caret>der\"",
                           "<caret>header?: (props: { pageTitle?: string }) => any")
      checkGotoDeclaration("pageT<caret>itle=\"Hello!\"",
                           "<caret>pageTitle?: string }")
      checkGotoDeclaration("day-o<caret>f-week=\"2\"",
                           "<caret>dayOfWeek: number }")
      checkGotoDeclaration("m<caret>sg=\"hello\"",
                           "<caret>msg: string }")
      checkGotoDeclaration("ms<caret>g=\"template\"",
                           "<caret>msg: string }")
    }
  }

  @Test
  fun testDefineSlotDefault() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      copyDirectoryToProject("defineSlotDefault", "")
      configureByText("Component.vue", """
      <script setup lang='ts'>
      import TextField from './TextField.vue'
      </script>

      <template>
        <TextField v-slot='{ field }'>
          <span v-bind='field.class'></span>
        </TextField>
      </template>
    """.trimIndent())

      assertEquals("default?: (props: { field: FieldSlotPropText }) => any", multiResolveSymbolReference("v-sl<caret>ot='{ field }'")
          .filterIsInstance<PolySymbol>()
          .asSingleSymbol()
          ?.asSafely<PsiLinkedPolySymbol>()?.linkedElement?.text)
    }
  }

  @Test
  fun testDefineSlotDefaultTemplate() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      copyDirectoryToProject("defineSlotDefault", "")
      configureByText("Component.vue", """
      <script setup lang='ts'>
      import TextField from './TextField.vue'
      </script>

      <template>
        <TextField>
          <template v-slot='{ field }'>
            {{ field.class }}
          </template>
        </TextField>
      </template>
    """.trimIndent())

      assertEquals("default?: (props: { field: FieldSlotPropText }) => any", multiResolveSymbolReference("v-sl<caret>ot='{ field }'")
          .filterIsInstance<PolySymbol>()
          .asSingleSymbol()
          ?.asSafely<PsiLinkedPolySymbol>()?.linkedElement?.text)
    }
  }

  @Test
  fun testDefineSlotDefaultNamed() {
    vue.doConfiguredTest(
      configureFile = false,
    ) {
      copyDirectoryToProject("defineSlotDefault", "")
      configureByText("Component.vue", """
      <script setup lang='ts'>
      import TextField from './TextField.vue'
      </script>

      <template>
        <TextField>
          <template v-slot:default='{ field }'>
            {{ field.style }}
          </template>
        </TextField>
      </template>
    """.trimIndent())

      assertEquals("default?: (props: { field: FieldSlotPropText }) => any", multiResolveSymbolReference("v-slot:def<caret>ault='{ field }'")
          .filterIsInstance<PolySymbol>()
          .asSingleSymbol()
          ?.asSafely<PsiLinkedPolySymbol>()?.linkedElement?.text)
    }
  }

  @Test
  fun testResolvePropFromComponentWithDefineOptionsAndRegularScript() {
    doGotoDeclarationInternalTest(
      fromSignature = "customPro<caret>perty=\"Hello!\"",
      declarationSignature = "defineProps<{ <caret>customProperty: string }>",
      expectedFileName = "HelloWorld.vue",
      "HelloWorld.vue" to """
      <script lang="ts">
      export const exportedFromScript = 123;
      </script>

      <script setup lang="ts">
      defineProps<{ customProperty: string }>()

      defineOptions({
        name: "BestComponentOfMyLife"
      })
      </script>
      
      <template></template>
    """.trimIndent(),
      "ComponentUsage.vue" to """
      <template>
        <best-component-of-my-life customProperty="Hello!"/>
      </template>

      <script setup lang="ts">
      import BestComponentOfMyLife from "./HelloWorld.vue";

      defineOptions({ name: 'SuperComp' });
      </script>
      """.trimIndent(),
    )
  }

  @Test
  fun testBindShorthand() {
    vue.doConfiguredTest(
      configureFileName = "${vue.getTestName(false)}.vue",
      dir = true,
    ) {
      val declarations = vue.fixture
        .multiResolveSymbolReference("v-bind:input<caret>Prop")
        .asSequence()
        .filterIsInstance<VueBindingShorthandSymbol>()
        .flatMap { it.nameSegments }
        .flatMap { it.symbols }
        .filterIsInstance<PsiLinkedPolySymbol>()
        .mapNotNull { if (it.linkedElement is JSImplicitElement) it.linkedElement?.context else it.linkedElement }
        .map { it.text }
        .toList()
      assertThat(declarations).containsOnly("inputProp = 'abc'", "inputProp?: string")
    }
  }

  @Test
  fun testNavigateThroughTypeofReferenceToImport() {
    vue.doGotoDeclarationTest(
      configureFileName = "${vue.getTestName(false)}.vue",
      dirName = "globalComponentsWithTypeofImport",
      dir = true,
      fromSignature = "ButtonS<caret>FC",
      declarationSignature = "eComponent(<caret>{\n  props: {\n",
      expectedFileName = "ButtonSFC.vue",
    )
  }

  @Test
  fun testResolveGlobalAppComponent() {
    vue.doGotoDeclarationTest(
      configureFileName = "ForComponent.vue",
      dir = true,
      fromSignature = "<Global<caret>Component></GlobalComponent>",
      declarationSignature = "defineComponent(<caret>{\n",
      expectedFileName = "GlobalComponent.vue",
    )
  }

  @Test
  fun testComponentCustomProperties() {
    vue.doGotoDeclarationTest(
      configureFileName = "${vue.getTestName(false)}.vue",
      dir = true,
      fromSignature = "{{\$te<caret>st}}",
      declarationSignature = "<caret>\$test: string",
      expectedFileName = "index.ts",
    )
  }
}

fun globalMixinText(): String {
  return """
  let mixin = {
      props: {
          hi2dden: {}
      }
  };

  Vue.mixin(mixin);

  Vue.mixin({
      props: {
          interestingProp: {},
          requiredMixinProp: {
            required: true
          }
      }
  });
  """
}

fun CodeInsightTestFixture.polySymbolSourceAtCaret(): PsiElement? =
  when (val symbol = symbolAtCaret()) {
    is PsiLinkedPolySymbol -> symbol.linkedElement
    is PolySymbolDeclaredInPsi -> symbol.sourceElement
    else -> null
  }
