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

import io.androidpoet.composeguard.quickfix.PassModifierFix
import io.androidpoet.composeguard.quickfix.SuppressComposeRuleFix
import io.androidpoet.composeguard.rules.AnalysisContext
import io.androidpoet.composeguard.rules.ComposableFunctionRule
import io.androidpoet.composeguard.rules.ComposeRuleViolation
import io.androidpoet.composeguard.rules.RuleCategory
import io.androidpoet.composeguard.rules.RuleSeverity
import io.androidpoet.composeguard.rules.getModifierParameter
import io.androidpoet.composeguard.rules.isComposable
import io.androidpoet.composeguard.rules.parameterFor
import io.androidpoet.composeguard.rules.resolveTarget
import org.jetbrains.kotlin.psi.KtBlockExpression
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtIfExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtParenthesizedExpression
import org.jetbrains.kotlin.psi.KtQualifiedExpression
import org.jetbrains.kotlin.psi.KtReturnExpression
import org.jetbrains.kotlin.psi.KtWhenExpression

public class ModifierForwardedToEveryBranchRule : ComposableFunctionRule() {

  override val id: String = "ModifierForwardedToEveryBranch"

  override val name: String = "Forward Modifier to Every Branch"

  override val description: String = """
    When one branch of a root-level if/when forwards the modifier parameter, every
    branch whose composable accepts a modifier should forward it too.
  """.trimIndent()

  override val category: RuleCategory = RuleCategory.MODIFIER

  override val severity: RuleSeverity = RuleSeverity.WARNING

  override val documentationUrl: String =
    "https://mrmans0n.github.io/compose-rules/latest/rules/#forward-modifiers-to-every-applicable-branch"

  override fun doAnalyze(
    function: KtNamedFunction,
    context: AnalysisContext,
  ): List<ComposeRuleViolation> {
    val modifierName = function.getModifierParameter(context.config)?.name ?: return emptyList()
    val root = function.bodyExpression?.singleStatement() ?: return emptyList()
    if (root !is KtIfExpression && root !is KtWhenExpression) return emptyList()

    val forwarding = root.branchCalls().mapNotNull { call ->
      call.forwards(modifierName, context)?.let { call to it }
    }
    if (forwarding.none { it.second }) return emptyList()

    return forwarding.filterNot { it.second }.map { (call, _) ->
      createViolation(
        element = call.calleeExpression ?: call,
        message = "Another branch forwards '$modifierName', but this one does not",
        tooltip = """
          Callers expect the modifier to apply whichever branch is shown. Pass it to every
          branch whose composable accepts a modifier.
        """.trimIndent(),
        quickFixes = listOf(PassModifierFix(modifierName), SuppressComposeRuleFix(id)),
      )
    }
  }

  private fun KtExpression.singleStatement(): KtExpression? = when (this) {
    is KtBlockExpression -> statements.singleOrNull()?.singleStatement()
    is KtParenthesizedExpression -> expression?.singleStatement()
    is KtReturnExpression -> returnedExpression?.singleStatement()
    else -> this
  }

  private fun KtExpression.branchCalls(): List<KtCallExpression> = when (val expression = singleStatement()) {
    is KtIfExpression -> expression.then?.branchCalls().orEmpty() + expression.`else`?.branchCalls().orEmpty()
    is KtWhenExpression -> expression.entries.flatMap { it.expression?.branchCalls().orEmpty() }
    is KtQualifiedExpression -> listOfNotNull(expression.selectorExpression as? KtCallExpression)
    is KtCallExpression -> listOf(expression)
    else -> emptyList()
  }

  /** True when the call forwards the modifier, false when it could but does not, null when unknown. */
  private fun KtCallExpression.forwards(modifierName: String, context: AnalysisContext): Boolean? {
    val target = resolveTarget() as? KtNamedFunction ?: return null
    if (!target.isComposable()) return null
    val targetModifier = target.getModifierParameter(context.config) ?: return null
    val argument = valueArguments.firstOrNull { parameterFor(it, target) == targetModifier } ?: return false
    val text = argument.getArgumentExpression()?.text ?: return null
    return when {
      text == modifierName || text.startsWith("$modifierName.") -> true
      text == "Modifier" || text.startsWith("Modifier.") -> false
      else -> null
    }
  }
}
