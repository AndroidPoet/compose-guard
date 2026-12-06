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

class ComputedStateRulesTest : RuleTestCase() {

  private val neverEqual = ComputedStateNeverEqualPolicyRule()
  private val write = ComputedStateWriteRule()

  fun test_neverEqualPolicy_isReported() {
    val violations = neverEqual.violationsInFile(
      "val show = computedStateOf(neverEqualPolicy()) { index > 0 }",
    )

    assertEquals(1, violations.size)
    assertEquals("neverEqualPolicy()", violations.single().element.text)
  }

  fun test_neverEqualPolicy_qualifiedAndNamed_isReported() {
    val violations = neverEqual.violationsInFile(
      "val show = computedStateOf(policy = androidx.compose.runtime.neverEqualPolicy()) { index > 0 }",
    )

    assertEquals(1, violations.size)
  }

  fun test_neverEqualPolicy_fixRemovesTheArgument() {
    val violation = neverEqual.violationsInFile(
      "val show = computedStateOf(neverEqualPolicy()) { index > 0 }",
    ).single()

    val text = applyFirstFix(violation)

    assertEquals("valshow=computedStateOf{index>0}", text)
  }

  fun test_defaultPolicy_isNotReported() {
    assertEmpty(neverEqual.violationsInFile("val show = computedStateOf { index > 0 }"))
  }

  fun test_neverEqualPolicyInDerivedState_isNotReported() {
    assertEmpty(neverEqual.violationsInFile("val show = derivedStateOf(neverEqualPolicy()) { index > 0 }"))
  }

  fun test_write_incrementOfDelegatedState_isReported() {
    val violations = write.violationsInFile(
      """
        @Composable fun Screen() {
          var calculations by remember { mutableIntStateOf(0) }
          val show by remember { computedStateOf { calculations++; index > 0 } }
        }
      """,
    )

    assertEquals(1, violations.size)
  }

  fun test_write_assignmentToStateValue_isReported() {
    val violations = write.violationsInFile(
      """
        class Holder {
          val hits = mutableStateOf(0)
          val show = computedStateOf { hits.value = 1; true }
        }
      """,
    )

    assertEquals(1, violations.size)
  }

  fun test_write_valueOfNonComposeHolder_isNotReported() {
    val violations = write.violationsInFile(
      """
        class Holder(val flow: MutableStateFlow<Int>) {
          val show = computedStateOf { flow.value = 1; true }
        }
      """,
    )

    assertEmpty(violations)
  }

  fun test_write_inDeferredLambda_isNotReported() {
    val violations = write.violationsInFile(
      """
        @Composable fun Screen() {
          var calculations by remember { mutableIntStateOf(0) }
          val show = computedStateOf { val later = { calculations++ }; true }
        }
      """,
    )

    assertEmpty(violations)
  }

  fun test_write_plusAssignOnValCollectionState_isNotReported() {
    val violations = write.violationsInFile(
      """
        @Composable fun Screen() {
          val seen by remember { mutableStateOf(mutableListOf<Int>()) }
          val show = computedStateOf { seen += 1; true }
        }
      """,
    )

    assertEmpty(violations)
  }

  fun test_write_readOnlyCalculation_isNotReported() {
    assertEmpty(write.violationsInFile("val show = computedStateOf { index > 0 }"))
  }
}
