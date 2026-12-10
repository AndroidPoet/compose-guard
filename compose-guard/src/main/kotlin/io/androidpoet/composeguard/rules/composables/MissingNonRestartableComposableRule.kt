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
import io.androidpoet.composeguard.quickfix.AddAnnotationFix
import io.androidpoet.composeguard.quickfix.SuppressComposeRuleFix
import io.androidpoet.composeguard.rules.AnalysisContext
import io.androidpoet.composeguard.rules.ComposableFunctionRule
import io.androidpoet.composeguard.rules.ComposeNames
import io.androidpoet.composeguard.rules.ComposeRuleViolation
import io.androidpoet.composeguard.rules.RuleCategory
import io.androidpoet.composeguard.rules.RuleSeverity
import io.androidpoet.composeguard.rules.isComposable
import io.androidpoet.composeguard.rules.resolveTarget
import io.androidpoet.composeguard.rules.returnsUnit
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtBlockExpression
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtConstantExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtSimpleNameExpression

public class MissingNonRestartableComposableRule : ComposableFunctionRule() {

  override val id: String = "MissingNonRestartableComposable"

  override val name: String = "Mark Pass-Through Composables Non-Restartable"

  override val description: String = """
    A Unit composable that only forwards its parameters to one other composable does
    not need its own restart scope. Consider @NonRestartableComposable.
  """.trimIndent()

  override val category: RuleCategory = RuleCategory.COMPOSABLE

  override val severity: RuleSeverity = RuleSeverity.WEAK_WARNING

  // The group annotations have source retention, so a composable from a compiled dependency may
  // already carry one without it being visible here. Findings need a human look: opt-in.
  override val enabledByDefault: Boolean = false

  override val documentationUrl: String =
    "https://mrmans0n.github.io/compose-rules/latest/rules/#mark-pass-through-composables-as-non-restartable"

  private val groupContractAnnotations = setOf(
    "NonRestartableComposable",
    "NonSkippableComposable",
    "ExplicitGroupsComposable",
    "ReadOnlyComposable",
  )

  private val excludedModifiers = listOf(
    KtTokens.OVERRIDE_KEYWORD,
    KtTokens.OPEN_KEYWORD,
    KtTokens.ABSTRACT_KEYWORD,
    KtTokens.EXPECT_KEYWORD,
    KtTokens.ACTUAL_KEYWORD,
    KtTokens.EXTERNAL_KEYWORD,
    KtTokens.INLINE_KEYWORD,
  )

  override fun shouldAnalyze(function: KtNamedFunction): Boolean {
    if (function.hasGroupContract() || excludedModifiers.any { function.hasModifier(it) }) return false
    if (PsiTreeUtil.getParentOfType(function, KtClass::class.java, true)?.isInterface() == true) return false
    return function.returnsUnit() && function.valueParameters.all { it.defaultValue.isPlainValue(function) }
  }

  override fun doAnalyze(
    function: KtNamedFunction,
    context: AnalysisContext,
  ): List<ComposeRuleViolation> {
    val call = function.singleCall() ?: return emptyList()
    val target = call.resolveTarget() as? KtNamedFunction ?: return emptyList()
    if (!target.isComposable() || !target.returnsUnit()) return emptyList()
    if (call.lambdaArguments.isNotEmpty()) return emptyList()
    if (!call.valueArguments.all { it.getArgumentExpression().isForwarded(function) }) return emptyList()

    return listOf(
      createViolation(
        element = function.nameIdentifier ?: function,
        message = "'${function.name}' only delegates to '${target.name}' and can be @NonRestartableComposable",
        tooltip = """
          A wrapper that only forwards its parameters adds a restart and skip boundary that
          does no work. @NonRestartableComposable removes it.
        """.trimIndent(),
        quickFixes = listOf(AddAnnotationFix(ComposeNames.NON_RESTARTABLE_COMPOSABLE), SuppressComposeRuleFix(id)),
      ),
    )
  }

  private fun KtNamedFunction.hasGroupContract(): Boolean {
    return annotationEntries.any { it.shortName?.asString() in groupContractAnnotations }
  }

  private fun KtNamedFunction.singleCall(): KtCallExpression? {
    val body = bodyExpression ?: return null
    val statement = if (body is KtBlockExpression) body.statements.singleOrNull() else body
    return statement as? KtCallExpression
  }

  private fun KtExpression?.isPlainValue(function: KtNamedFunction): Boolean {
    return this == null || this is KtConstantExpression || isForwarded(function)
  }

  /** A bare reference to one of the wrapper's own parameters: nothing is calculated on the way. */
  private fun KtExpression?.isForwarded(function: KtNamedFunction): Boolean {
    val name = this as? KtSimpleNameExpression ?: return false
    val parameter = name.resolveTarget() as? KtParameter ?: return false
    return parameter in function.valueParameters
  }
}
