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

class MissingNonRestartableComposableRuleTest : RuleTestCase() {

  private val rule = MissingNonRestartableComposableRule()

  private val declarations = """
    annotation class Composable
    annotation class NonRestartableComposable
    @Composable fun AvatarContent(name: String, size: Int = 40) {}
    @Composable fun Slot(content: @Composable () -> Unit) {}
    fun log(name: String) {}
  """.trimIndent()

  private fun violations(function: String) = rule.violationsIn("Avatar", "$declarations\n$function")

  fun test_isOptIn() {
    assertFalse(rule.enabledByDefault)
  }

  fun test_expressionBodyDelegation_isReported() {
    val violations = violations("@Composable fun Avatar(name: String) = AvatarContent(name)")

    assertEquals(1, violations.size)
    assertEquals("Avatar", violations.single().element.text)
  }

  fun test_blockBodyDelegation_isReported() {
    assertEquals(1, violations("@Composable fun Avatar(name: String) { AvatarContent(name = name) }").size)
  }

  fun test_calculatedArgument_isNotReported() {
    assertEmpty(violations("@Composable fun Avatar(name: String) = AvatarContent(name.trim())"))
  }

  fun test_lambdaArgument_isNotReported() {
    assertEmpty(violations("@Composable fun Avatar(name: String) = Slot { AvatarContent(name) }"))
  }

  fun test_moreThanOneStatement_isNotReported() {
    assertEmpty(violations("@Composable fun Avatar(name: String) { log(name); AvatarContent(name) }"))
  }

  fun test_alreadyAnnotated_isNotReported() {
    assertEmpty(violations("@NonRestartableComposable @Composable fun Avatar(name: String) = AvatarContent(name)"))
  }

  fun test_delegatesToAPlainFunction_isNotReported() {
    assertEmpty(violations("@Composable fun Avatar(name: String) = log(name)"))
  }

  fun test_inlineComposable_isNotReported() {
    assertEmpty(violations("@Composable inline fun Avatar(name: String) = AvatarContent(name)"))
  }
}
