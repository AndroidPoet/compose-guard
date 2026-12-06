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

import com.intellij.psi.util.PsiTreeUtil
import io.androidpoet.composeguard.quickfix.SuppressComposeRuleFix
import io.androidpoet.composeguard.rules.AnalysisContext
import io.androidpoet.composeguard.rules.ComposableFunctionRule
import io.androidpoet.composeguard.rules.ComposeRuleViolation
import io.androidpoet.composeguard.rules.RuleCategory
import io.androidpoet.composeguard.rules.RuleSeverity
import io.androidpoet.composeguard.rules.eagerDescendants
import io.androidpoet.composeguard.rules.resolveTarget
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtLambdaExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtSimpleNameExpression
import org.jetbrains.kotlin.psi.KtValueArgumentName

public class StaleRememberUpdatedStateRule : ComposableFunctionRule() {

  override val id: String = "StaleRememberUpdatedState"

  override val name: String = "No Eager rememberUpdatedState Read in remember"

  override val description: String = """
    Reading a rememberUpdatedState value directly inside a remember initializer
    captures only the first value. Key the remember call or defer the read.
  """.trimIndent()

  override val category: RuleCategory = RuleCategory.STATE

  override val severity: RuleSeverity = RuleSeverity.WARNING

  override val documentationUrl: String =
    "https://mrmans0n.github.io/compose-rules/latest/rules/#do-not-eagerly-read-rememberupdatedstate-in-remember"

  private val memoizingCalls = setOf("remember", "rememberSaveable", "retain")

  private class UpdatedState(val property: KtProperty, val name: String, val delegated: Boolean, val sources: List<String>)

  override fun doAnalyze(
    function: KtNamedFunction,
    context: AnalysisContext,
  ): List<ComposeRuleViolation> {
    val body = function.bodyExpression ?: return emptyList()
    val updatedStates = PsiTreeUtil.findChildrenOfType(body, KtProperty::class.java).mapNotNull { it.asUpdatedState() }
    if (updatedStates.isEmpty()) return emptyList()

    return PsiTreeUtil.findChildrenOfType(body, KtCallExpression::class.java)
      .filter { it.calleeExpression?.text in memoizingCalls }
      .flatMap { call -> staleReads(call, updatedStates) }
      .distinct()
      .map { read ->
        createViolation(
          element = read,
          message = "'${read.text}' is read once and goes stale inside this remember",
          tooltip = """
            rememberUpdatedState keeps the latest value, but a remember initializer runs
            only once, so it keeps the value from the first composition.

            Defer the read into a lambda, or pass the source value as a remember key.
          """.trimIndent(),
          quickFixes = listOf(SuppressComposeRuleFix(id)),
        )
      }
  }

  private fun KtProperty.asUpdatedState(): UpdatedState? {
    if (!isLocal) return null
    val name = name ?: return null
    val call = when (val expression = delegateExpression ?: initializer) {
      is KtCallExpression -> expression
      is KtDotQualifiedExpression -> expression.selectorExpression as? KtCallExpression
      else -> null
    } ?: return null
    if (call.calleeExpression?.text != "rememberUpdatedState") return null
    val sources = call.valueArguments.mapNotNull { it.getArgumentExpression()?.text }
    return UpdatedState(this, name, hasDelegate(), sources)
  }

  private fun staleReads(call: KtCallExpression, updatedStates: List<UpdatedState>): List<KtSimpleNameExpression> {
    val calculation = call.lambdaArguments.lastOrNull()?.getLambdaExpression()
      ?: call.valueArguments.lastOrNull()?.getArgumentExpression() as? KtLambdaExpression
      ?: return emptyList()
    val keys = call.valueArguments
      .mapNotNull { it.getArgumentExpression() }
      .filterNot { it is KtLambdaExpression }
      .map { it.text }
    val candidates = updatedStates
      .filter { it.property.textOffset < call.textOffset }
      .filterNot { state -> keys.any { it == state.name || it == "${state.name}.value" || it in state.sources } }
      .associateBy { it.name }
    if (candidates.isEmpty()) return emptyList()

    val calculationBody = calculation.bodyExpression ?: return emptyList()
    return calculationBody.eagerDescendants()
      .filterIsInstance<KtSimpleNameExpression>()
      .filter { read ->
        val state = candidates[read.getReferencedName()] ?: return@filter false
        if (read.parent is KtValueArgumentName) return@filter false
        if ((read.resolveTarget() ?: state.property) != state.property) return@filter false
        state.delegated || read.isReceiverOfValue()
      }
      .toList()
  }

  private fun KtExpression.isReceiverOfValue(): Boolean {
    val qualified = parent as? KtDotQualifiedExpression ?: return false
    return qualified.receiverExpression == this && qualified.selectorExpression?.text == "value"
  }
}
