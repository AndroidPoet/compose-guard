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

import com.intellij.openapi.util.text.StringUtil
import com.intellij.psi.util.PsiTreeUtil
import io.androidpoet.composeguard.quickfix.RemoveArgumentFix
import io.androidpoet.composeguard.quickfix.SuppressComposeRuleFix
import io.androidpoet.composeguard.rules.AnalysisContext
import io.androidpoet.composeguard.rules.ComposeRule
import io.androidpoet.composeguard.rules.ComposeRuleViolation
import io.androidpoet.composeguard.rules.RuleCategory
import io.androidpoet.composeguard.rules.RuleSeverity
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtElement
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtParenthesizedExpression
import org.jetbrains.kotlin.psi.KtQualifiedExpression

internal const val COMPUTED_STATE_OF = "computedStateOf"

/** Calls to `computedStateOf` anywhere in the file: it is also valid outside composables. */
internal fun KtFile.computedStateOfCalls(): List<KtCallExpression> {
  if (StringUtil.indexOf(viewProvider.contents, COMPUTED_STATE_OF) < 0) return emptyList()
  return PsiTreeUtil.findChildrenOfType(this, KtCallExpression::class.java)
    .filter { it.calleeExpression?.text == COMPUTED_STATE_OF }
}

public class ComputedStateNeverEqualPolicyRule : ComposeRule {

  override val id: String = "ComputedStateNeverEqualPolicy"

  override val name: String = "No neverEqualPolicy in computedStateOf"

  override val description: String = """
    computedStateOf only invalidates its readers when the result changes. With
    neverEqualPolicy() no two results are equal, so every change invalidates them.
  """.trimIndent()

  override val category: RuleCategory = RuleCategory.STATE

  override val severity: RuleSeverity = RuleSeverity.WARNING

  override val documentationUrl: String =
    "https://mrmans0n.github.io/compose-rules/latest/rules/#do-not-use-neverequalpolicy-with-computedstateof"

  override fun analyzeElement(element: KtElement, context: AnalysisContext): List<ComposeRuleViolation> {
    val file = element as? KtFile ?: return emptyList()
    return file.computedStateOfCalls()
      .flatMap { it.valueArguments }
      .mapNotNull { it.getArgumentExpression() }
      .filter { it.isNeverEqualPolicyCall() }
      .map { policy ->
        createViolation(
          element = policy,
          message = "neverEqualPolicy() defeats computedStateOf",
          tooltip = """
            With neverEqualPolicy() every change in the state read by the calculation
            invalidates the readers. Use the default policy, or read the state directly.
          """.trimIndent(),
          quickFixes = listOf(RemoveArgumentFix("Remove neverEqualPolicy()"), SuppressComposeRuleFix(id)),
        )
      }
  }

  private fun KtExpression.isNeverEqualPolicyCall(): Boolean = when (this) {
    is KtParenthesizedExpression -> expression?.isNeverEqualPolicyCall() == true
    is KtQualifiedExpression -> selectorExpression?.isNeverEqualPolicyCall() == true
    is KtCallExpression -> calleeExpression?.text == "neverEqualPolicy"
    else -> false
  }
}
