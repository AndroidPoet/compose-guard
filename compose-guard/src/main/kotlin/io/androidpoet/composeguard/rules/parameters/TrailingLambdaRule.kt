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
package io.androidpoet.composeguard.rules.parameters

import io.androidpoet.composeguard.config.ComposeGuardConfig
import io.androidpoet.composeguard.quickfix.MoveToTrailingLambdaFix
import io.androidpoet.composeguard.quickfix.SuppressComposeRuleFix
import io.androidpoet.composeguard.rules.AnalysisContext
import io.androidpoet.composeguard.rules.ComposableFunctionRule
import io.androidpoet.composeguard.rules.ComposeRuleViolation
import io.androidpoet.composeguard.rules.RuleCategory
import io.androidpoet.composeguard.rules.RuleSeverity
import io.androidpoet.composeguard.rules.emitsComposableContent
import io.androidpoet.composeguard.rules.hasModifierParameter
import io.androidpoet.composeguard.rules.isComposableLambda
import io.androidpoet.composeguard.rules.isLambdaTypeText
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtParameter

public class TrailingLambdaRule : ComposableFunctionRule() {
  override val id: String = "TrailingLambda"
  override val name: String = "Trailing Lambda Rules"
  override val description: String = "Content slots should be trailing lambdas; event handlers (onX) should not."
  override val category: RuleCategory = RuleCategory.PARAMETER
  override val severity: RuleSeverity = RuleSeverity.WEAK_WARNING
  override val documentationUrl: String = "https://mrmans0n.github.io/compose-rules/latest/rules/#slots-for-main-content-should-be-the-trailing-lambda"

  override fun doAnalyze(function: KtNamedFunction, context: AnalysisContext): List<ComposeRuleViolation> {
    // An override inherits its parameter order from the supertype and cannot move the content slot
    // to the trailing position, so the reorder fix is not actionable.
    if (function.hasModifier(KtTokens.OVERRIDE_KEYWORD)) return emptyList()

    val config = context.config
    val params = function.valueParameters
    if (params.isEmpty()) return emptyList()
    val violations = mutableListOf<ComposeRuleViolation>()
    val lastParam = params.last()

    if (lastParam.isTrailingEventLambda(config) && function.isSlotStyleComposable(config)) {
      violations.add(
        createViolation(
          element = lastParam.nameIdentifier ?: lastParam,
          message = "Event handler '${lastParam.name}' should not be trailing lambda",
          tooltip = "Content slots should be trailing lambdas, not event handlers.",
          quickFixes = listOf(
            SuppressComposeRuleFix(id),
          ),
        ),
      )
    }

    val contentLambdas = params.filter { it.isComposableLambda(config) }
    // Only enforce trailing position when there is a single content slot. With multiple slots
    // (e.g. Scaffold's topBar/bottomBar/content) exactly one can be trailing and which one is the
    // API author's choice, so a non-last slot named 'content' is not a violation.
    if (contentLambdas.size == 1) {
      val mainContent = contentLambdas.first()
      if (mainContent.name == "content" && mainContent != lastParam) {
        violations.add(
          createViolation(
            element = mainContent.nameIdentifier ?: mainContent,
            message = "Content slot should be the trailing lambda",
            tooltip = "Move content slot to the last position for better call-site syntax.",
            quickFixes = listOf(
              MoveToTrailingLambdaFix(),
              SuppressComposeRuleFix(id),
            ),
          ),
        )
      }
    }

    return violations
  }

  private fun KtNamedFunction.isSlotStyleComposable(config: ComposeGuardConfig): Boolean {
    return valueParameters.any { it.isComposableLambda(config) } ||
      (hasModifierParameter(config) && emitsComposableContent(config))
  }

  private fun KtParameter.isTrailingEventLambda(config: ComposeGuardConfig): Boolean {
    val paramName = name ?: return false
    if (!isEventLambdaName(paramName)) return false
    if (hasDefaultValue()) return false
    val typeText = typeReference?.text ?: return false
    return typeText.isLambdaTypeText(config) &&
      !typeText.contains("@Composable") &&
      !config.isTreatedAsComposableLambda(typeText)
  }

  internal fun isEventLambdaName(name: String): Boolean {
    return name.length > 2 &&
      name.startsWith("on") &&
      name[2].isUpperCase()
  }
}
