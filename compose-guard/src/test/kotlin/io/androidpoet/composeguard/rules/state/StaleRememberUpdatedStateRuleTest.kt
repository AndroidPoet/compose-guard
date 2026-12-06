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

class StaleRememberUpdatedStateRuleTest : RuleTestCase() {

  private val rule = StaleRememberUpdatedStateRule()

  fun test_delegatedValueReadInRemember_isReported() {
    val violations = rule.violationsIn(
      "DialogActions",
      """
        @Composable fun DialogActions(onDismiss: () -> Unit) {
          val latestOnDismiss by rememberUpdatedState(onDismiss)
          val dismissAction = remember { Action(onDismiss = latestOnDismiss) }
        }
      """,
    )

    assertEquals(1, violations.size)
    assertEquals("latestOnDismiss", violations.single().element.text)
  }

  fun test_stateValueReadInRememberSaveable_isReported() {
    val violations = rule.violationsIn(
      "DialogActions",
      """
        @Composable fun DialogActions(onDismiss: () -> Unit) {
          val latest = rememberUpdatedState(onDismiss)
          val dismissAction = rememberSaveable { Action(latest.value) }
        }
      """,
    )

    assertEquals(1, violations.size)
  }

  fun test_readDeferredIntoLambda_isNotReported() {
    val violations = rule.violationsIn(
      "DialogActions",
      """
        @Composable fun DialogActions(onDismiss: () -> Unit) {
          val latestOnDismiss by rememberUpdatedState(onDismiss)
          val dismissAction = remember { { latestOnDismiss() } }
        }
      """,
    )

    assertEmpty(violations)
  }

  fun test_rememberKeyedOnSource_isNotReported() {
    val violations = rule.violationsIn(
      "DialogActions",
      """
        @Composable fun DialogActions(onDismiss: () -> Unit) {
          val latestOnDismiss by rememberUpdatedState(onDismiss)
          val dismissAction = remember(onDismiss) { Action(onDismiss = latestOnDismiss) }
        }
      """,
    )

    assertEmpty(violations)
  }

  fun test_stateObjectPassedWithoutReadingValue_isNotReported() {
    val violations = rule.violationsIn(
      "DialogActions",
      """
        @Composable fun DialogActions(onDismiss: () -> Unit) {
          val latest = rememberUpdatedState(onDismiss)
          val dismissAction = remember { Action(latest) }
        }
      """,
    )

    assertEmpty(violations)
  }

  fun test_ordinaryRememberedValue_isNotReported() {
    val violations = rule.violationsIn(
      "DialogActions",
      """
        @Composable fun DialogActions(title: String) {
          val upper = remember { title.uppercase() }
        }
      """,
    )

    assertEmpty(violations)
  }
}
