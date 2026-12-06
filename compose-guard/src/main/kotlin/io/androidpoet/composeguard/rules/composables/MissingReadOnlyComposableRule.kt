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
import io.androidpoet.composeguard.quickfix.AddAnnotationFix
import io.androidpoet.composeguard.quickfix.SuppressComposeRuleFix
import io.androidpoet.composeguard.rules.AnalysisContext
import io.androidpoet.composeguard.rules.ComposableFunctionRule
import io.androidpoet.composeguard.rules.ComposeNames
import io.androidpoet.composeguard.rules.ComposeRuleViolation
import io.androidpoet.composeguard.rules.RuleCategory
import io.androidpoet.composeguard.rules.RuleSeverity
import io.androidpoet.composeguard.rules.eagerDescendants
import io.androidpoet.composeguard.rules.hasAnnotation
import io.androidpoet.composeguard.rules.isEagerScopeLambda
import io.androidpoet.composeguard.rules.isFromLibrary
import io.androidpoet.composeguard.rules.resolveTarget
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtArrayAccessExpression
import org.jetbrains.kotlin.psi.KtBinaryExpression
import org.jetbrains.kotlin.psi.KtBlockExpression
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtLambdaExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtPsiUtil
import org.jetbrains.kotlin.psi.KtSimpleNameExpression
import org.jetbrains.kotlin.psi.KtUnaryExpression

public class MissingReadOnlyComposableRule : ComposableFunctionRule() {

  override val id: String = "MissingReadOnlyComposable"

  override val name: String = "Mark Read-Only Composables"

  override val description: String = """
    A composable that only reads composition data (composition locals, other
    read-only composables) can be marked @ReadOnlyComposable.
  """.trimIndent()

  override val category: RuleCategory = RuleCategory.COMPOSABLE

  override val severity: RuleSeverity = RuleSeverity.WEAK_WARNING

  override val documentationUrl: String =
    "https://mrmans0n.github.io/compose-rules/latest/rules/#mark-read-only-composables-as-read-only"

  private val neverCallingOperators = setOf(KtTokens.ANDAND, KtTokens.OROR, KtTokens.ELVIS, KtTokens.EQEQEQ, KtTokens.EXCLEQEQEQ)
  private val equalityOperators = setOf(KtTokens.EQEQ, KtTokens.EXCLEQ)
  private val incrementTokens = setOf(KtTokens.PLUSPLUS, KtTokens.MINUSMINUS)

  override fun shouldAnalyze(function: KtNamedFunction): Boolean {
    return !function.hasAnnotation(ComposeNames.READ_ONLY_COMPOSABLE) &&
      !function.hasModifier(KtTokens.OVERRIDE_KEYWORD)
  }

  override fun doAnalyze(
    function: KtNamedFunction,
    context: AnalysisContext,
  ): List<ComposeRuleViolation> {
    val body = function.bodyExpression ?: return emptyList()
    if ((body as? KtBlockExpression)?.statements?.isEmpty() == true) return emptyList()

    var readsComposition = false
    for (element in sequenceOf<PsiElement>(body) + body.eagerDescendants()) {
      when (element.readOnlyVerdict()) {
        Verdict.BLOCKS -> return emptyList()
        Verdict.READS -> readsComposition = true
        Verdict.NEUTRAL -> Unit
      }
    }
    if (!readsComposition) return emptyList()

    return listOf(
      createViolation(
        element = function.nameIdentifier ?: function,
        message = "'${function.name}' only reads composition data and can be @ReadOnlyComposable",
        tooltip = """
          Marking it @ReadOnlyComposable tells callers about the narrower contract and lets
          other read-only composables call it.
        """.trimIndent(),
        quickFixes = listOf(AddAnnotationFix(ComposeNames.READ_ONLY_COMPOSABLE), SuppressComposeRuleFix(id)),
      ),
    )
  }

  private enum class Verdict { READS, NEUTRAL, BLOCKS }

  private fun CompositionUse.verdict(): Verdict = when (this) {
    CompositionUse.READ_ONLY -> Verdict.READS
    CompositionUse.NONE -> Verdict.NEUTRAL
    CompositionUse.FULL, CompositionUse.UNKNOWN -> Verdict.BLOCKS
  }

  private fun PsiElement.readOnlyVerdict(): Verdict = when (this) {
    is KtCallExpression -> when (val use = compositionUse()) {
      // A non-composable call is only harmless when it is a scope function or a library call
      // without a lambda: anything declared in this module may do arbitrary work.
      CompositionUse.NONE -> if (isScopeFunctionCall() || isLambdaLessLibraryCall()) Verdict.NEUTRAL else Verdict.BLOCKS
      else -> use.verdict()
    }
    is KtSimpleNameExpression -> when {
      isCallee() || this is org.jetbrains.kotlin.psi.KtOperationReferenceExpression -> Verdict.NEUTRAL
      else -> when (val use = compositionUse()) {
        CompositionUse.NONE -> if (readsPropertyWithOwnAccessor()) Verdict.BLOCKS else Verdict.NEUTRAL
        else -> use.verdict()
      }
    }
    is KtArrayAccessExpression -> Verdict.BLOCKS
    is KtUnaryExpression -> if (operationToken in incrementTokens) Verdict.BLOCKS else Verdict.NEUTRAL
    is KtBinaryExpression -> if (isHarmlessOperator()) Verdict.NEUTRAL else Verdict.BLOCKS
    else -> Verdict.NEUTRAL
  }

  private fun KtCallExpression.isScopeFunctionCall(): Boolean {
    return lambdaArguments.singleOrNull()?.getLambdaExpression()?.isEagerScopeLambda() == true
  }

  private fun KtCallExpression.isLambdaLessLibraryCall(): Boolean {
    if (valueArguments.any { it.getArgumentExpression() is KtLambdaExpression }) return false
    return resolveTarget()?.isFromLibrary() == true
  }

  private fun KtSimpleNameExpression.readsPropertyWithOwnAccessor(): Boolean {
    val property = resolveTarget() as? KtProperty ?: return false
    return !property.isFromLibrary() && (property.getter?.hasBody() == true || property.hasDelegate())
  }

  private fun KtBinaryExpression.isHarmlessOperator(): Boolean {
    val token = operationToken
    if (token == KtTokens.EQ || token in KtTokens.AUGMENTED_ASSIGNMENTS) return false
    if (token in neverCallingOperators) return true
    if (token in equalityOperators && listOfNotNull(left, right).any { KtPsiUtil.isNullConstant(it) }) return true
    return operationReference.resolveTarget()?.isFromLibrary() == true
  }
}
