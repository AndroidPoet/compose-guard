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

class ConditionHoistRuleTest : RuleTestCase() {

  private val rule = ConditionHoistRule()

  private fun violations(body: String) =
    rule.violationsIn("Content", "@Composable fun Content(show: Boolean) { $body }")

  fun test_layoutWrappingOnlyAConditional_isReported() {
    val violations = violations("""Column { if (show) { Text("Hello") } }""")

    assertEquals(1, violations.size)
    assertEquals("Column", violations.single().element.text)
  }

  fun test_conditionalWithElse_isNotReported() {
    assertEmpty(violations("""Column { if (show) { Text("a") } else { Text("b") } }"""))
  }

  fun test_layoutWithSibling_isNotReported() {
    assertEmpty(violations("""Column { Text("title"); if (show) { Text("Hello") } }"""))
  }

  fun test_layoutWithArguments_isNotReported() {
    assertEmpty(violations("""Column(modifier = Modifier.padding(8.dp)) { if (show) { Text("Hello") } }"""))
  }

  fun test_slotWithParameter_isNotReported() {
    assertEmpty(violations("""Box { scope -> if (show) { Text("Hello") } }"""))
  }

  fun test_conditionalWithoutContent_isNotReported() {
    assertEmpty(violations("""Column { if (show) { log("shown") } }"""))
  }

  fun test_unknownLayout_isNotReported() {
    assertEmpty(violations("""Scaffold { if (show) { Text("Hello") } }"""))
  }
}
