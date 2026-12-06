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
package io.androidpoet.composeguard.rules.effects

import io.androidpoet.composeguard.rules.RuleTestCase

class UnnecessaryLaunchedEffectRuleTest : RuleTestCase() {

  private val rule = UnnecessaryLaunchedEffectRule()

  private val declarations = """
    annotation class Composable
    class Analytics { fun trackScreen(id: String) {} ; suspend fun flush() {} }
  """.trimIndent()

  private fun violations(body: String) = rule.violationsIn(
    "Screen",
    "$declarations\n@Composable fun Screen(screenId: String, analytics: Analytics, onShown: () -> Unit) { $body }",
  )

  private fun addKeyedSideEffect() {
    myFixture.addFileToProject(
      "androidx/compose/runtime/EffectsKt.java",
      """
        package androidx.compose.runtime;
        public final class EffectsKt {
          public static void SideEffect(Object effect, Object composer, int changed) {}
          public static void SideEffect(Object key1, Object effect, Object composer, int changed) {}
        }
      """.trimIndent(),
    )
  }

  fun test_isOptIn() {
    assertFalse(rule.enabledByDefault)
  }

  fun test_onlyNonSuspendingCalls_isReported() {
    addKeyedSideEffect()

    val violations = violations("LaunchedEffect(screenId) { analytics.trackScreen(screenId) }")

    assertEquals(1, violations.size)
    assertEquals("LaunchedEffect", violations.single().element.text)
  }

  fun test_plainCallbackInvocation_isReported() {
    addKeyedSideEffect()

    assertEquals(1, violations("LaunchedEffect(screenId) { onShown() }").size)
  }

  fun test_withoutKeyedSideEffectOnTheClasspath_isNotReported() {
    assertEmpty(violations("LaunchedEffect(screenId) { analytics.trackScreen(screenId) }"))
  }

  fun test_suspendingCall_isNotReported() {
    addKeyedSideEffect()

    assertEmpty(violations("LaunchedEffect(screenId) { analytics.flush() }"))
  }

  fun test_unresolvedCall_isNotReported() {
    addKeyedSideEffect()

    assertEmpty(violations("LaunchedEffect(screenId) { delay(100) }"))
  }

  fun test_nestedLambda_isNotReported() {
    addKeyedSideEffect()

    assertEmpty(violations("LaunchedEffect(screenId) { analytics.let { it.trackScreen(screenId) } }"))
  }

  fun test_focusRequest_isNotReported() {
    addKeyedSideEffect()

    assertEmpty(violations("LaunchedEffect(screenId) { analytics.requestFocus() }"))
  }
}
