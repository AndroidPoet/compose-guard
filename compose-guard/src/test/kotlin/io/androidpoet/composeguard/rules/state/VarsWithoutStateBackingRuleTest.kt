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
package io.androidpoet.composeguard.rules.state

import io.androidpoet.composeguard.rules.RuleTestCase

class VarsWithoutStateBackingRuleTest : RuleTestCase() {

  private val rule = VarsWithoutStateBackingRule()

  fun test_plainLocalVar_isReported() {
    val violations = rule.violationsIn("Counter", "@Composable fun Counter() { var count = 0 }")

    assertEquals(1, violations.size)
    assertEquals("count", violations.single().element.text)
  }

  fun test_varInContentLambda_isReported() {
    val violations = rule.violationsIn("Counter", "@Composable fun Counter() { Column { var count = 0 } }")

    assertEquals(1, violations.size)
  }

  fun test_varInScopeFunction_isReported() {
    val violations = rule.violationsIn("Counter", "@Composable fun Counter(a: Int) { a.let { var count = it } }")

    assertEquals(1, violations.size)
  }

  fun test_varInResolvedComposableSlot_isReported() {
    val violations = rule.violationsIn(
      "Counter",
      """
        annotation class Composable
        @Composable fun slot(content: @Composable () -> Unit) {}
        @Composable fun Counter() { slot { var count = 0 } }
      """,
    )

    assertEquals(1, violations.size)
  }

  fun test_delegatedVar_isNotReported() {
    val violations = rule.violationsIn(
      "Counter",
      "@Composable fun Counter() { var count by remember { mutableStateOf(0) } }",
    )

    assertEmpty(violations)
  }

  fun test_val_isNotReported() {
    val violations = rule.violationsIn("Counter", "@Composable fun Counter() { val count = 0 }")

    assertEmpty(violations)
  }

  fun test_varInEventHandler_isNotReported() {
    val violations = rule.violationsIn(
      "Counter",
      "@Composable fun Counter() { Button(onClick = { var clicks = 0 }) { } }",
    )

    assertEmpty(violations)
  }

  fun test_varInRememberCalculation_isNotReported() {
    val violations = rule.violationsIn(
      "Counter",
      "@Composable fun Counter() { val total = remember { var sum = 0; sum } }",
    )

    assertEmpty(violations)
  }

  fun test_varInResolvedPlainLambda_isNotReported() {
    val violations = rule.violationsIn(
      "Counter",
      """
        annotation class Composable
        fun Wrapper(action: () -> Unit) {}
        @Composable fun Counter() { Wrapper { var count = 0 } }
      """,
    )

    assertEmpty(violations)
  }

  fun test_varInLocalClass_isNotReported() {
    val violations = rule.violationsIn(
      "Counter",
      "@Composable fun Counter() { class Holder { fun run() { var count = 0 } } }",
    )

    assertEmpty(violations)
  }
}
