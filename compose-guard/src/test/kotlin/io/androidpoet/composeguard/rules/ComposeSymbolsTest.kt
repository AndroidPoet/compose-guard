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
package io.androidpoet.composeguard.rules

import io.androidpoet.composeguard.rules.state.MutableStateParameterRule

class ComposeSymbolsTest : RuleTestCase() {

  fun test_isComposable_importAlias_isRecognised() {
    val function = function(
      "Screen",
      """
        import androidx.compose.runtime.Composable as Ui

        @Ui fun Screen() {}
      """,
    )

    assertTrue(function.isComposable())
  }

  fun test_isComposable_sameNameImportedFromAnotherPackage_isNotCompose() {
    val function = function(
      "Screen",
      """
        import com.other.di.Composable

        @Composable fun Screen() {}
      """,
    )

    assertFalse(function.isComposable())
  }

  fun test_isComposable_fullyQualified_isRecognised() {
    val function = function("Screen", "@androidx.compose.runtime.Composable fun Screen() {}")

    assertTrue(function.isComposable())
  }

  fun test_isComposable_qualifiedWithAnotherPackage_isNotCompose() {
    val function = function("Screen", "@com.other.Composable fun Screen() {}")

    assertFalse(function.isComposable())
  }

  fun test_isComposable_unresolvedShortName_fallsBackToTheName() {
    val function = function("Screen", "@Composable fun Screen() {}")

    assertTrue(function.isComposable())
  }

  fun test_isModifierType_sameNameImportedFromAnotherPackage_isNotCompose() {
    val function = function(
      "Screen",
      """
        import com.game.rules.Modifier

        @Composable fun Screen(modifier: Modifier) {}
      """,
    )

    assertFalse(function.hasModifierParameter())
  }

  fun test_isModifierType_importAlias_isRecognised() {
    val function = function(
      "Screen",
      """
        import androidx.compose.ui.Modifier as UiModifier

        @Composable fun Screen(modifier: UiModifier) {}
      """,
    )

    assertTrue(function.hasModifierParameter())
  }

  fun test_mutableStateParameter_sameNameImportedFromAnotherPackage_isNotReported() {
    val violations = MutableStateParameterRule().violationsIn(
      "Screen",
      """
        import com.app.mvi.MutableState

        @Composable fun Screen(state: MutableState<Int>) {}
      """,
    )

    assertEmpty(violations)
  }

  fun test_isComposableLambda_resolvedPlainLambdaParameter_isNotComposable() {
    val function = function(
      "Screen",
      """
        annotation class Composable
        fun Wrapper(action: () -> Unit) {}
        @Composable fun Screen() { Wrapper { } }
      """,
    )
    val lambda = com.intellij.psi.util.PsiTreeUtil.findChildOfType(function, org.jetbrains.kotlin.psi.KtLambdaExpression::class.java)!!

    assertFalse(lambda.isComposableLambda())
  }
}
