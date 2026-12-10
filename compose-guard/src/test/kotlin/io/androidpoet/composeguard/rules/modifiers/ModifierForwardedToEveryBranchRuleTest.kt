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
package io.androidpoet.composeguard.rules.modifiers

import io.androidpoet.composeguard.rules.RuleTestCase

class ModifierForwardedToEveryBranchRuleTest : RuleTestCase() {

  private val rule = ModifierForwardedToEveryBranchRule()

  private val declarations = """
    annotation class Composable
    @Composable fun LoadingContent(modifier: Modifier = Modifier) {}
    @Composable fun LoadedContent(modifier: Modifier = Modifier) {}
    @Composable fun Divider() {}
  """.trimIndent()

  private fun violations(body: String) = rule.violationsIn(
    "Content",
    "$declarations\n@Composable fun Content(loading: Boolean, modifier: Modifier = Modifier) { $body }",
  )

  fun test_oneBranchForwards_otherIsReported() {
    val violations = violations("if (loading) { LoadingContent() } else { LoadedContent(modifier) }")

    assertEquals(1, violations.size)
    assertEquals("LoadingContent", violations.single().element.text)
  }

  fun test_branchPassingFreshModifier_isReported() {
    val violations = violations(
      "if (loading) { LoadingContent(Modifier.padding(4)) } else { LoadedContent(modifier = modifier.fillMaxSize()) }",
    )

    assertEquals(1, violations.size)
  }

  fun test_whenBranches_areChecked() {
    val violations = violations("when (loading) { true -> LoadingContent() else -> LoadedContent(modifier) }")

    assertEquals(1, violations.size)
  }

  fun test_fixPassesTheModifier() {
    val violation = violations("if (loading) { LoadingContent() } else { LoadedContent(modifier) }").single()

    val text = applyFirstFix(violation)

    assertTrue(text, text.contains("LoadingContent(modifier=modifier)"))
  }

  fun test_fixReplacesAFreshModifierChain() {
    val violation = violations(
      "if (loading) { LoadingContent(Modifier.padding(4)) } else { LoadedContent(modifier) }",
    ).single()

    val text = applyFirstFix(violation)

    assertTrue(text, text.contains("LoadingContent(modifier.padding(4))"))
  }

  fun test_everyBranchForwards_isNotReported() {
    assertEmpty(violations("if (loading) { LoadingContent(modifier) } else { LoadedContent(modifier) }"))
  }

  fun test_noBranchForwards_isNotReported() {
    assertEmpty(violations("if (loading) { LoadingContent() } else { LoadedContent() }"))
  }

  fun test_branchWhoseComposableTakesNoModifier_isNotReported() {
    assertEmpty(violations("if (loading) { Divider() } else { LoadedContent(modifier) }"))
  }

  fun test_unresolvedCall_isNotReported() {
    assertEmpty(violations("if (loading) { Spinner() } else { LoadedContent(modifier) }"))
  }

  fun test_conditionalThatIsNotTheRoot_isNotReported() {
    assertEmpty(violations("Divider(); if (loading) { LoadingContent() } else { LoadedContent(modifier) }"))
  }
}
