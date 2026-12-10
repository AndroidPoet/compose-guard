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

import io.androidpoet.composeguard.quickfix.SuppressComposeRuleFix
import io.androidpoet.composeguard.rules.AnalysisContext
import io.androidpoet.composeguard.rules.ComposableFunctionRule
import io.androidpoet.composeguard.rules.ComposeRuleViolation
import io.androidpoet.composeguard.rules.RuleCategory
import io.androidpoet.composeguard.rules.RuleSeverity
import io.androidpoet.composeguard.rules.refersTo
import org.jetbrains.kotlin.psi.KtNamedFunction

public class StateParameterRule : ComposableFunctionRule() {

  override val id: String = "StateParameter"

  override val name: String = "Don't Use State as Parameter"

  override val description: String = """
    State<T> should not be passed as a parameter. Pass the value itself and expose
    callbacks to report changes.
  """.trimIndent()

  override val category: RuleCategory = RuleCategory.STATE

  override val severity: RuleSeverity = RuleSeverity.WARNING

  override val documentationUrl: String =
    "https://mrmans0n.github.io/compose-rules/latest/rules/#do-not-use-state-as-a-parameter"

  private val stateTypes = listOf("State", "IntState", "LongState", "FloatState", "DoubleState")
    .map { "androidx.compose.runtime.$it" }

  override fun doAnalyze(
    function: KtNamedFunction,
    context: AnalysisContext,
  ): List<ComposeRuleViolation> {
    return function.valueParameters.mapNotNull { param ->
      val typeReference = param.typeReference ?: return@mapNotNull null
      if (stateTypes.none { typeReference.refersTo(it) }) return@mapNotNull null
      createViolation(
        element = typeReference,
        message = "Don't use State<T> as a parameter",
        tooltip = """
          Passing State as a parameter hands a state holder to the component instead of a
          value, which makes it harder to reuse and test.

          Change:
            @Composable
            fun Counter(count: State<Int>) { ... }

          To:
            @Composable
            fun Counter(count: Int) { ... }
        """.trimIndent(),
        quickFixes = listOf(SuppressComposeRuleFix(id)),
      )
    }
  }
}
