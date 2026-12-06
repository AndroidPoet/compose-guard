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

    val branches = root.branchCalls().mapNotNull { it.modifierForwarding(modifierName, context) }
    if (branches.none { it.forwards }) return emptyList()

    return branches.filterNot { it.forwards }.map { branch ->
      createViolation(
        element = branch.call.calleeExpression ?: branch.call,
        message = "Another branch forwards '$modifierName', but this one does not",
        tooltip = """
          Callers expect the modifier to apply whichever branch is shown. Pass it to every
          branch whose composable accepts a modifier.
        """.trimIndent(),
        quickFixes = listOf(
          PassModifierFix(modifierName, branch.parameterName, branch.argumentIndex),
          SuppressComposeRuleFix(id),
        ),
      )
    }
  }

  /** A branch call whose composable accepts a modifier, and what it currently does with ours. */
  private class Branch(val call: KtCallExpression, val forwards: Boolean, val parameterName: String, val argumentIndex: Int?)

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

  /** Null when the call cannot take the modifier, or when what it passes cannot be judged. */
  private fun KtCallExpression.modifierForwarding(modifierName: String, context: AnalysisContext): Branch? {
    val target = resolveTarget() as? KtNamedFunction ?: return null
    if (!target.isComposable()) return null
    val parameterName = target.getModifierParameter(context.config)?.name ?: return null
    val argumentIndex = valueArguments.indexOfFirst { parameterFor(it, target)?.name == parameterName }
    if (argumentIndex < 0) return Branch(this, forwards = false, parameterName, argumentIndex = null)
    val text = valueArguments[argumentIndex].getArgumentExpression()?.text ?: return null
    return when {
      text == modifierName || text.startsWith("$modifierName.") -> Branch(this, true, parameterName, argumentIndex)
      text == "Modifier" || text.startsWith("Modifier.") -> Branch(this, false, parameterName, argumentIndex)
      else -> null
    }
  }
}
