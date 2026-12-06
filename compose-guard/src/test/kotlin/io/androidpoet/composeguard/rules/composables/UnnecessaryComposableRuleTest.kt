/*
 * Designed and developed by 2025 androidpoet (Ranbir Singh)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.androidpoet.composeguard.rules.composables

import io.androidpoet.composeguard.rules.RuleTestCase

class UnnecessaryComposableRuleTest : RuleTestCase() {

  private val rule = UnnecessaryComposableRule()

  private val declarations = """
    annotation class Composable
    @Composable fun Label(text: String) {}
    fun clean(name: String): String = name
    class Counter { var count by Delegate() }
  """.trimIndent()

  private fun violations(function: String, name: String = "formatLabel") =
    rule.violationsIn(name, "$declarations\n$function")

  fun test_plainHelper_isReported() {
    val violations = violations("@Composable fun formatLabel(name: String): String = clean(name)")

    assertEquals(1, violations.size)
    assertEquals("formatLabel", violations.single().element.text)
  }

  fun test_fixRemovesComposable() {
    val violation = violations("@Composable fun formatLabel(name: String): String = clean(name)").single()

    val text = applyFirstFix(violation)

    assertTrue(text, text.contains("funformatLabel(name:String):String=clean(name)"))
    assertFalse(text, text.contains("@ComposablefunformatLabel"))
  }

  fun test_callsAComposable_isNotReported() {
    assertEmpty(violations("@Composable fun formatLabel(name: String) { Label(clean(name)) }"))
  }

  fun test_callsAComposableInsideALambda_isNotReported() {
    assertEmpty(violations("@Composable fun formatLabel(names: List<String>) { names.forEach { Label(it) } }"))
  }

  fun test_unresolvedCall_isNotReported() {
    assertEmpty(violations("@Composable fun formatLabel(name: String): String = name.trim()"))
  }

  fun test_composableDefaultValue_isNotReported() {
    assertEmpty(violations("@Composable fun formatLabel(name: String = remembered()): String = clean(name)"))
  }

  fun test_readsStateValue_isNotReported() {
    assertEmpty(violations("@Composable fun formatLabel(name: State<String>): String = clean(name.value)"))
  }

  fun test_readsCompositionLocal_isNotReported() {
    assertEmpty(violations("@Composable fun formatLabel(): String = clean(LocalName.current)"))
  }

  fun test_readsDelegatedProperty_isNotReported() {
    assertEmpty(violations("@Composable fun formatLabel(counter: Counter): String = clean(\"${'$'}{counter.count}\")"))
  }

  fun test_hasComposableSlot_isNotReported() {
    assertEmpty(violations("@Composable fun formatLabel(content: @Composable () -> Unit): String = clean(\"\")"))
  }

  fun test_emptyBody_isNotReported() {
    assertEmpty(violations("@Composable fun formatLabel() { }"))
  }

  fun test_override_isNotReported() {
    val violations = violations("class Impl : Base() { @Composable override fun formatLabel(n: String) = clean(n) }")

    assertEmpty(violations)
  }

  fun test_interfaceMember_isNotReported() {
    assertEmpty(violations("interface Formatter { @Composable fun formatLabel(n: String): String = clean(n) }"))
  }
}
