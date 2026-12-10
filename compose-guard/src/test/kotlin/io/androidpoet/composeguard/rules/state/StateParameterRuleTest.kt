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

class StateParameterRuleTest : RuleTestCase() {

  private val rule = StateParameterRule()

  fun test_stateParameter_isReported() {
    val violations = rule.violationsIn("Counter", "@Composable fun Counter(count: State<Int>) {}")

    assertEquals(1, violations.size)
  }

  fun test_nullableState_isReported() {
    val violations = rule.violationsIn("Counter", "@Composable fun Counter(count: State<Int>?) {}")

    assertEquals(1, violations.size)
  }

  fun test_primitiveState_isReported() {
    val violations = rule.violationsIn("Counter", "@Composable fun Counter(count: IntState) {}")

    assertEquals(1, violations.size)
  }

  fun test_importAlias_isReported() {
    val violations = rule.violationsIn(
      "Counter",
      """
        import androidx.compose.runtime.State as ComposeState

        @Composable fun Counter(count: ComposeState<Int>) {}
      """,
    )

    assertEquals(1, violations.size)
  }

  fun test_ownStateClassFromAnotherPackage_isNotReported() {
    val violations = rule.violationsIn(
      "Counter",
      """
        import com.app.mvi.State

        @Composable fun Counter(count: State<Int>) {}
      """,
    )

    assertEmpty(violations)
  }

  fun test_lambdaReturningState_isNotReported() {
    val violations = rule.violationsIn("Counter", "@Composable fun Counter(count: () -> State<Int>) {}")

    assertEmpty(violations)
  }

  fun test_plainValue_isNotReported() {
    val violations = rule.violationsIn("Counter", "@Composable fun Counter(count: Int, uiState: UiState) {}")

    assertEmpty(violations)
  }
}
