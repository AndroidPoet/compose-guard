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

import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import io.androidpoet.composeguard.quickfix.SuppressComposeRuleFix
import io.androidpoet.composeguard.rules.AnalysisContext
import io.androidpoet.composeguard.rules.ComposableFunctionRule
import io.androidpoet.composeguard.rules.ComposeRuleViolation
import io.androidpoet.composeguard.rules.RuleCategory
import io.androidpoet.composeguard.rules.RuleSeverity
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtFunctionLiteral
import org.jetbrains.kotlin.psi.KtLambdaArgument
import org.jetbrains.kotlin.psi.KtLambdaExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtValueArgument

public class ComposableNestingDepthRule : ComposableFunctionRule() {
  override val id: String = "ComposableNestingDepth"
  override val name: String = "Composable Nesting Depth"
  override val description: String = "Deeply nested composable calls are hard to read; extract the inner content into its own composable."
  override val category: RuleCategory = RuleCategory.COMPOSABLE
  override val severity: RuleSeverity = RuleSeverity.WEAK_WARNING
  override val enabledByDefault: Boolean = false
  override val documentationUrl: String =
    "https://github.com/mrmans0n/compose-rules/blob/main/rules/common/src/main/kotlin/io/nlopez/compose/rules/ComposableNestingDepth.kt"

  override fun doAnalyze(function: KtNamedFunction, context: AnalysisContext): List<ComposeRuleViolation> {
    val threshold = context.config.composableNestingDepthThreshold
    val body = function.bodyExpression ?: function.bodyBlockExpression ?: return emptyList()
    val violations = mutableListOf<ComposeRuleViolation>()

    for (call in PsiTreeUtil.findChildrenOfType(body, KtCallExpression::class.java)) {
      val callName = call.calleeExpression?.text ?: continue
      if (callName.firstOrNull()?.isUpperCase() != true) continue
      val depth = call.nestingDepth(function)
      if (depth != threshold + 1) continue
      violations.add(
        createViolation(
          element = call.calleeExpression ?: call,
          message = "'$callName' is nested $depth composables deep (limit $threshold)",
          tooltip = """
            Composable content nested more than $threshold levels deep is hard to follow.
            Extract the inner content into its own composable function.

            Configure the limit with compose_composable_nesting_depth_threshold in .editorconfig.
          """.trimIndent(),
          quickFixes = listOf(SuppressComposeRuleFix(id)),
        ),
      )
    }
    return violations
  }

  private fun KtCallExpression.nestingDepth(function: KtNamedFunction): Int {
    var depth = 1
    var current: PsiElement? = parent
    while (current != null && current != function) {
      if (current is KtFunctionLiteral && current.owningCall()?.isComposableCall() == true) depth++
      current = current.parent
    }
    return depth
  }

  private fun KtCallExpression.isComposableCall(): Boolean = calleeExpression?.text?.firstOrNull()?.isUpperCase() == true

  private fun KtFunctionLiteral.owningCall(): KtCallExpression? {
    val lambda = parent as? KtLambdaExpression ?: return null
    return when (val argument = lambda.parent) {
      is KtLambdaArgument -> argument.parent as? KtCallExpression
      is KtValueArgument -> argument.parent?.parent as? KtCallExpression
      else -> null
    }
  }
}
