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

class ReadOnlyComposableRulesTest : RuleTestCase() {

  private val invalid = InvalidReadOnlyComposableRule()
  private val missing = MissingReadOnlyComposableRule()

  private val declarations = """
    annotation class Composable
    annotation class ReadOnlyComposable
    val LocalSpacing = compositionLocalOf { 0 }
    @Composable fun Label(text: String) {}
    @ReadOnlyComposable @Composable fun spacing(): Int = 8
    fun double(value: Int): Int = value * 2
  """.trimIndent()

  private fun code(function: String) = "$declarations\n$function"

  fun test_invalid_callingAnEmittingComposable_isReported() {
    val violations = invalid.violationsIn(
      "AvatarLabel",
      code("@ReadOnlyComposable @Composable fun AvatarLabel(name: String) { Label(name) }"),
    )

    assertEquals(1, violations.size)
    assertEquals("Label", violations.single().element.text)
  }

  fun test_invalid_invokingAComposableSlot_isReported() {
    val violations = invalid.violationsIn(
      "Wrapper",
      code("@ReadOnlyComposable @Composable fun Wrapper(content: @Composable () -> Unit) { content() }"),
    )

    assertEquals(1, violations.size)
  }

  fun test_invalid_fixRemovesTheAnnotation() {
    val violation = invalid.violationsIn(
      "AvatarLabel",
      code("@ReadOnlyComposable @Composable fun AvatarLabel(name: String) { Label(name) }"),
    ).single()

    val text = applyFirstFix(violation)

    assertTrue(text, text.contains("@ComposablefunAvatarLabel"))
    assertFalse(text, text.contains("@ReadOnlyComposable@ComposablefunAvatarLabel"))
  }

  fun test_invalid_callingOnlyReadOnlyComposables_isNotReported() {
    val violations = invalid.violationsIn(
      "gap",
      code("@ReadOnlyComposable @Composable fun gap(): Int = spacing() + LocalSpacing.current"),
    )

    assertEmpty(violations)
  }

  fun test_invalid_withoutTheAnnotation_isNotAnalyzed() {
    assertEmpty(invalid.violationsIn("Avatar", code("@Composable fun Avatar(name: String) { Label(name) }")))
  }

  fun test_missing_onlyReadsACompositionLocal_isReported() {
    val violations = missing.violationsIn("gap", code("@Composable fun gap(): Int = LocalSpacing.current"))

    assertEquals(1, violations.size)
    assertEquals("gap", violations.single().element.text)
  }

  fun test_missing_onlyCallsReadOnlyComposable_isReported() {
    val violations = missing.violationsIn("gap", code("@Composable fun gap(): Int = spacing()"))

    assertEquals(1, violations.size)
  }

  fun test_missing_fixAddsAnnotationAndImport() {
    val violation = missing.violationsIn(
      "gap",
      "package app\n" + code("@Composable fun gap(): Int = spacing()"),
    ).single()

    val text = applyFirstFix(violation)

    assertTrue(text, text.contains("importandroidx.compose.runtime.ReadOnlyComposable"))
    assertTrue(text, text.contains("@ReadOnlyComposable"))
  }

  fun test_missing_callsAnEmittingComposable_isNotReported() {
    assertEmpty(missing.violationsIn("Avatar", code("@Composable fun Avatar(name: String) { Label(name) }")))
  }

  fun test_missing_callsAFunctionOfThisModule_isNotReported() {
    assertEmpty(missing.violationsIn("gap", code("@Composable fun gap(): Int = double(spacing())")))
  }

  fun test_missing_callsSomethingUnresolved_isNotReported() {
    assertEmpty(missing.violationsIn("gap", code("@Composable fun gap(): Int = spacing() + mystery()")))
  }

  fun test_missing_usesNoComposition_isNotReported() {
    assertEmpty(missing.violationsIn("gap", code("@Composable fun gap(a: Int?): Int = a ?: 0")))
  }

  fun test_missing_alreadyReadOnly_isNotReported() {
    assertEmpty(missing.violationsIn("spacing", declarations))
  }

  fun test_missing_override_isNotReported() {
    val violations = missing.violationsIn(
      "gap",
      code("class Theme : Base() { @Composable override fun gap(): Int = spacing() }"),
    )

    assertEmpty(violations)
  }
}
