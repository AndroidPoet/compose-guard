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

import io.androidpoet.composeguard.quickfix.SuppressComposeRuleFix
import io.androidpoet.composeguard.rules.AnalysisContext
import io.androidpoet.composeguard.rules.ComposeNames
import io.androidpoet.composeguard.rules.ComposeRule
import io.androidpoet.composeguard.rules.ComposeRuleViolation
import io.androidpoet.composeguard.rules.RuleCategory
import io.androidpoet.composeguard.rules.RuleSeverity
import io.androidpoet.composeguard.rules.eagerDescendants
import io.androidpoet.composeguard.rules.isDelegatedToComposeState
import io.androidpoet.composeguard.rules.refersTo
import io.androidpoet.composeguard.rules.resolveTarget
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtBinaryExpression
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtElement
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtLambdaExpression
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtParenthesizedExpression
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtQualifiedExpression
import org.jetbrains.kotlin.psi.KtSimpleNameExpression
import org.jetbrains.kotlin.psi.KtUnaryExpression

public class ComputedStateWriteRule : ComposeRule {

  override val id: String = "ComputedStateWrite"

  override val name: String = "No State Writes in computedStateOf"

  override val description: String = """
    The calculation of computedStateOf runs in a read-only snapshot. Writing to state
    in it throws an IllegalStateException at runtime.
  """.trimIndent()

  override val category: RuleCategory = RuleCategory.STATE

  override val severity: RuleSeverity = RuleSeverity.WARNING

  override val documentationUrl: String =
    "https://mrmans0n.github.io/compose-rules/latest/rules/#do-not-write-to-state-in-computedstateof"

  private val primitiveValueNames = setOf("intValue", "longValue", "floatValue", "doubleValue")
  private val mutableStateFactory = Regex("mutable(Int|Long|Float|Double)?StateOf")
  private val incrementTokens = setOf(KtTokens.PLUSPLUS, KtTokens.MINUSMINUS)

  override fun analyzeElement(element: KtElement, context: AnalysisContext): List<ComposeRuleViolation> {
    val file = element as? KtFile ?: return emptyList()
    return file.computedStateOfCalls().flatMap { call ->
      val calculation = call.calculationLambda()?.bodyExpression ?: return@flatMap emptyList()
      calculation.eagerDescendants().filter { it.isStateWrite() }.map { write ->
        createViolation(
          element = write,
          message = "State write inside computedStateOf throws at runtime",
          tooltip = """
            The calculation of computedStateOf is read-only: unlike derivedStateOf, writing
            to any state in it throws an IllegalStateException when the value is read.
          """.trimIndent(),
          quickFixes = listOf(SuppressComposeRuleFix(id)),
        )
      }.toList()
    }
  }

  private fun KtCallExpression.calculationLambda(): KtLambdaExpression? {
    return lambdaArguments.lastOrNull()?.getLambdaExpression()
      ?: valueArguments.firstNotNullOfOrNull { it.getArgumentExpression() as? KtLambdaExpression }
  }

  private fun com.intellij.psi.PsiElement.isStateWrite(): Boolean = when (this) {
    is KtBinaryExpression -> {
      val token = operationToken
      val target = left
      when {
        token == KtTokens.EQ -> target.isComposeState(requireVar = false)
        // `+=` on a `val` holding a collection calls plusAssign: it mutates in place, no state write.
        token in KtTokens.AUGMENTED_ASSIGNMENTS -> target.isComposeState(requireVar = true)
        else -> false
      }
    }
    is KtUnaryExpression -> operationToken in incrementTokens && baseExpression.isComposeState(requireVar = false)
    else -> false
  }

  private fun KtExpression?.isComposeState(requireVar: Boolean): Boolean {
    var expression = this
    while (expression is KtParenthesizedExpression) expression = expression.expression
    if (expression is KtQualifiedExpression) {
      val selector = expression.selectorExpression?.text ?: return false
      if (selector in primitiveValueNames) return true
      return selector == "value" && expression.receiverExpression.holdsMutableState()
    }
    val property = (expression as? KtSimpleNameExpression)?.resolveTarget() as? KtProperty ?: return false
    return property.isDelegatedToComposeState() && (!requireVar || property.isVar)
  }

  /** `value` is too common a name to trust: the receiver must be declared as Compose state. */
  private fun KtExpression.holdsMutableState(): Boolean {
    val declaration = (this as? KtSimpleNameExpression)?.resolveTarget() ?: return false
    val (type, initializer) = when (declaration) {
      is KtProperty -> declaration.typeReference to declaration.initializer
      is KtParameter -> declaration.typeReference to null
      else -> return false
    }
    if (type?.refersTo(ComposeNames.MUTABLE_STATE) == true) return true
    val calls = listOfNotNull(initializer as? KtCallExpression) +
      com.intellij.psi.util.PsiTreeUtil.findChildrenOfType(initializer, KtCallExpression::class.java)
    return calls.any { it.calleeExpression?.text?.let(mutableStateFactory::matches) == true }
  }
}
