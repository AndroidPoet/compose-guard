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
import io.androidpoet.composeguard.quickfix.RemoveAnnotationFix
import io.androidpoet.composeguard.quickfix.SuppressComposeRuleFix
import io.androidpoet.composeguard.rules.AnalysisContext
import io.androidpoet.composeguard.rules.ComposableFunctionRule
import io.androidpoet.composeguard.rules.ComposeNames
import io.androidpoet.composeguard.rules.ComposeRuleViolation
import io.androidpoet.composeguard.rules.RuleCategory
import io.androidpoet.composeguard.rules.RuleSeverity
import io.androidpoet.composeguard.rules.eagerDescendants
import io.androidpoet.composeguard.rules.hasAnnotation
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtSimpleNameExpression

public class InvalidReadOnlyComposableRule : ComposableFunctionRule() {

  override val id: String = "InvalidReadOnlyComposable"

  override val name: String = "Read-Only Composables Must Not Emit"

  override val description: String = """
    @ReadOnlyComposable promises the function only reads composition data. It may
    only call other @ReadOnlyComposable composables.
  """.trimIndent()

  override val category: RuleCategory = RuleCategory.COMPOSABLE

  override val severity: RuleSeverity = RuleSeverity.WARNING

  override val documentationUrl: String =
    "https://mrmans0n.github.io/compose-rules/latest/rules/#do-not-mark-composables-that-emit-content-as-read-only"

  override fun shouldAnalyze(function: KtNamedFunction): Boolean {
    return function.hasAnnotation(ComposeNames.READ_ONLY_COMPOSABLE)
  }

  override fun doAnalyze(
    function: KtNamedFunction,
    context: AnalysisContext,
  ): List<ComposeRuleViolation> {
    val body = function.bodyExpression ?: return emptyList()
    val offender = (sequenceOf<PsiElement>(body) + body.eagerDescendants()).firstOrNull { element ->
      when (element) {
        is KtCallExpression -> element.compositionUse() == CompositionUse.FULL
        is KtSimpleNameExpression -> element.isValueRead() && element.compositionUse() == CompositionUse.FULL
        else -> false
      }
    } ?: return emptyList()

    val reported = (offender as? KtCallExpression)?.calleeExpression ?: offender
    return listOf(
      createViolation(
        element = reported,
        message = "'${reported.text}' is not read-only, so '${function.name}' cannot be @ReadOnlyComposable",
        tooltip = """
          A @ReadOnlyComposable function must not emit UI, run effects or otherwise change
          the composition. Remove the annotation, or only call read-only composables.
        """.trimIndent(),
        quickFixes = listOf(RemoveAnnotationFix(ComposeNames.READ_ONLY_COMPOSABLE), SuppressComposeRuleFix(id)),
      ),
    )
  }
}
