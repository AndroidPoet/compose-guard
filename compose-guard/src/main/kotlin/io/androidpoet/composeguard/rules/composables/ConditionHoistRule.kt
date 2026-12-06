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

import com.intellij.psi.util.PsiTreeUtil
import io.androidpoet.composeguard.quickfix.SuppressComposeRuleFix
import io.androidpoet.composeguard.rules.AnalysisContext
import io.androidpoet.composeguard.rules.ComposableFunctionRule
import io.androidpoet.composeguard.rules.ComposeRuleViolation
import io.androidpoet.composeguard.rules.RuleCategory
import io.androidpoet.composeguard.rules.RuleSeverity
import io.androidpoet.composeguard.rules.isContentEmittingStatement
import io.androidpoet.composeguard.rules.nonEmittingEffectComposables
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtIfExpression
import org.jetbrains.kotlin.psi.KtNamedFunction

public class ConditionHoistRule : ComposableFunctionRule() {

  override val id: String = "ConditionHoist"

  override val name: String = "Hoist Single Conditional Layout Content"

  override val description: String = """
    A layout whose only content is one conditional child is emitted even when the
    condition is false. Hoist the condition outside the layout.
  """.trimIndent()

  override val category: RuleCategory = RuleCategory.COMPOSABLE

  override val severity: RuleSeverity = RuleSeverity.WEAK_WARNING

  override val documentationUrl: String =
    "https://mrmans0n.github.io/compose-rules/latest/rules/#hoist-single-conditional-layout-content"

  private val layouts = setOf("Column", "Row", "Box", "FlowRow", "FlowColumn")

  override fun doAnalyze(
    function: KtNamedFunction,
    context: AnalysisContext,
  ): List<ComposeRuleViolation> {
    val body = function.bodyExpression ?: return emptyList()
    val calls = listOfNotNull(body as? KtCallExpression) + PsiTreeUtil.findChildrenOfType(body, KtCallExpression::class.java)
    val knownLayouts = layouts + context.config.contentEmitters

    return calls.filter { it.wrapsOnlyAConditional(knownLayouts) }.map { layout ->
      val layoutName = layout.calleeExpression?.text
      createViolation(
        element = layout.calleeExpression ?: layout,
        message = "'$layoutName' only wraps a conditional child; hoist the condition outside it",
        tooltip = """
          Change:
            $layoutName {
              if (condition) { Content() }
            }

          To:
            if (condition) {
              $layoutName { Content() }
            }
        """.trimIndent(),
        quickFixes = listOf(SuppressComposeRuleFix(id)),
      )
    }
  }

  private fun KtCallExpression.wrapsOnlyAConditional(knownLayouts: Set<String>): Boolean {
    if (calleeExpression?.text !in knownLayouts) return false
    // Any explicit argument (a modifier, an arrangement) means the layout is doing work of its own.
    if (valueArgumentList?.arguments?.isNotEmpty() == true) return false
    val content = lambdaArguments.singleOrNull()?.getLambdaExpression() ?: return false
    if (content.valueParameters.isNotEmpty()) return false
    val conditional = content.bodyExpression?.statements?.singleOrNull() as? KtIfExpression ?: return false
    if (conditional.`else` != null) return false
    val then = conditional.then ?: return false
    val emitted = listOfNotNull(then as? KtCallExpression) + PsiTreeUtil.findChildrenOfType(then, KtCallExpression::class.java)
    return emitted.any { call ->
      val name = call.calleeExpression?.text ?: return@any false
      name.firstOrNull()?.isUpperCase() == true && name !in nonEmittingEffectComposables && call.isContentEmittingStatement()
    }
  }
}
