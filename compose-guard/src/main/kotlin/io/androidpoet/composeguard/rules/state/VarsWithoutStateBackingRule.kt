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

import com.intellij.psi.PsiElement
import io.androidpoet.composeguard.quickfix.SuppressComposeRuleFix
import io.androidpoet.composeguard.rules.AnalysisContext
import io.androidpoet.composeguard.rules.ComposableFunctionRule
import io.androidpoet.composeguard.rules.ComposeRuleViolation
import io.androidpoet.composeguard.rules.RuleCategory
import io.androidpoet.composeguard.rules.RuleSeverity
import io.androidpoet.composeguard.rules.isComposableLambda
import io.androidpoet.composeguard.rules.isEagerScopeLambda
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtLambdaExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtProperty

public class VarsWithoutStateBackingRule : ComposableFunctionRule() {

  override val id: String = "VarsWithoutStateBacking"

  override val name: String = "Back Composable vars with State"

  override val description: String = """
    A local var in a composable is reset on every recomposition and Compose cannot
    observe it. Back it with snapshot state.
  """.trimIndent()

  override val category: RuleCategory = RuleCategory.STATE

  override val severity: RuleSeverity = RuleSeverity.WARNING

  override val documentationUrl: String =
    "https://mrmans0n.github.io/compose-rules/latest/rules/#back-composable-vars-with-state"

  override fun doAnalyze(
    function: KtNamedFunction,
    context: AnalysisContext,
  ): List<ComposeRuleViolation> {
    val body = function.bodyExpression ?: return emptyList()
    val unbacked = mutableListOf<KtProperty>()
    collect(body, inComposableScope = true, unbacked)
    return unbacked.map { property ->
      createViolation(
        element = property.nameIdentifier ?: property,
        message = "Local var '${property.name}' is not backed by State",
        tooltip = """
          This value can change without invalidating composition, and it is reset on
          every recomposition.

          Change:
            var count = 0

          To:
            var count by remember { mutableStateOf(0) }
        """.trimIndent(),
        quickFixes = listOf(SuppressComposeRuleFix(id)),
      )
    }
  }

  private fun collect(element: PsiElement, inComposableScope: Boolean, unbacked: MutableList<KtProperty>) {
    for (child in element.children) {
      when (child) {
        // Nested functions are analyzed on their own; class bodies are not composable scopes.
        is KtNamedFunction, is KtClassOrObject -> continue
        is KtLambdaExpression -> {
          val scope = child.isComposableLambda() || (inComposableScope && child.isEagerScopeLambda())
          collect(child, scope, unbacked)
        }
        is KtProperty -> {
          if (inComposableScope && child.isVar && child.isLocal && !child.hasDelegate()) unbacked.add(child)
          collect(child, inComposableScope, unbacked)
        }
        else -> collect(child, inComposableScope, unbacked)
      }
    }
  }
}
