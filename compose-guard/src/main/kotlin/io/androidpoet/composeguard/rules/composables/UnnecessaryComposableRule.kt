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
import io.androidpoet.composeguard.quickfix.RemoveAnnotationFix
import io.androidpoet.composeguard.quickfix.SuppressComposeRuleFix
import io.androidpoet.composeguard.rules.AnalysisContext
import io.androidpoet.composeguard.rules.ComposableFunctionRule
import io.androidpoet.composeguard.rules.ComposeNames
import io.androidpoet.composeguard.rules.ComposeRuleViolation
import io.androidpoet.composeguard.rules.RuleCategory
import io.androidpoet.composeguard.rules.RuleSeverity
import io.androidpoet.composeguard.rules.hasAnnotation
import io.androidpoet.composeguard.rules.isFromLibrary
import io.androidpoet.composeguard.rules.resolveTarget
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtBlockExpression
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtQualifiedExpression
import org.jetbrains.kotlin.psi.KtSimpleNameExpression

public class UnnecessaryComposableRule : ComposableFunctionRule() {

  override val id: String = "UnnecessaryComposable"

  override val name: String = "Don't Mark Plain Functions as Composable"

  override val description: String = """
    A function that calls no composables and reads no composition data does not need
    @Composable, which only restricts where it can be called from.
  """.trimIndent()

  override val category: RuleCategory = RuleCategory.COMPOSABLE

  override val severity: RuleSeverity = RuleSeverity.WEAK_WARNING

  override val documentationUrl: String =
    "https://mrmans0n.github.io/compose-rules/latest/rules/#do-not-mark-functions-as-composable-when-they-dont-need-it"

  private val contractModifiers = listOf(
    KtTokens.OVERRIDE_KEYWORD,
    KtTokens.OPEN_KEYWORD,
    KtTokens.ABSTRACT_KEYWORD,
    KtTokens.EXPECT_KEYWORD,
    KtTokens.ACTUAL_KEYWORD,
    KtTokens.EXTERNAL_KEYWORD,
  )

  private val stateValueNames = setOf("value", "intValue", "longValue", "floatValue", "doubleValue", "current")

  override fun shouldAnalyze(function: KtNamedFunction): Boolean {
    if (function.hasAnnotation(ComposeNames.READ_ONLY_COMPOSABLE)) return false
    // The signature of these is a contract fixed elsewhere.
    if (contractModifiers.any { function.hasModifier(it) }) return false
    if (PsiTreeUtil.getParentOfType(function, KtClass::class.java, true)?.isInterface() == true) return false
    // A composable slot makes this a composable API even if the body does not invoke it yet.
    val slotTypes = function.valueParameters.map { it.typeReference } + function.receiverTypeReference
    return slotTypes.none { it?.text?.contains("@Composable") == true }
  }

  override fun doAnalyze(
    function: KtNamedFunction,
    context: AnalysisContext,
  ): List<ComposeRuleViolation> {
    val body = function.bodyExpression ?: return emptyList()
    if ((body as? KtBlockExpression)?.statements?.isEmpty() == true) return emptyList()

    val evaluated = listOf(body) + function.valueParameters.mapNotNull { it.defaultValue }
    if (evaluated.any { it.mayUseComposition() }) return emptyList()

    return listOf(
      createViolation(
        element = function.nameIdentifier ?: function,
        message = "'${function.name}' does not use composition and should not be @Composable",
        tooltip = """
          This function calls no composables and reads no composition data. As a regular
          function it can be called from anywhere, not only from a composable scope.
        """.trimIndent(),
        quickFixes = listOf(RemoveAnnotationFix(ComposeNames.COMPOSABLE), SuppressComposeRuleFix(id)),
      ),
    )
  }

  /**
   * Deliberately one-sided: anything that cannot be proven free of composition counts as using it,
   * including calls inside nested lambdas (an inline lambda is still part of this composable).
   */
  private fun PsiElement.mayUseComposition(): Boolean {
    val elements = sequenceOf(this) + PsiTreeUtil.findChildrenOfType(this, PsiElement::class.java).asSequence()
    return elements.any { element ->
      when (element) {
        is KtCallExpression ->
          element.calleeExpression?.text == "TODO" || element.compositionUse() != CompositionUse.NONE
        is KtSimpleNameExpression -> element.isValueRead() && element.mayReadComposition()
        else -> false
      }
    }
  }

  private fun KtSimpleNameExpression.mayReadComposition(): Boolean {
    val isSelector = (parent as? KtQualifiedExpression)?.selectorExpression == this
    if (isSelector && getReferencedName() in stateValueNames) return true
    if (compositionUse() != CompositionUse.NONE) return true
    val property = resolveTarget() as? KtProperty ?: return false
    if (property.hasDelegate()) return true
    return property.isFromLibrary() && property.containingKtFile.packageFqName.asString().contains("compose")
  }
}
