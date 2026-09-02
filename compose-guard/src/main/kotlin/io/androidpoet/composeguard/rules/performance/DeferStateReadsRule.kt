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
package io.androidpoet.composeguard.rules.performance

import com.intellij.psi.util.PsiTreeUtil
import io.androidpoet.composeguard.quickfix.SuppressComposeRuleFix
import io.androidpoet.composeguard.quickfix.UseLambdaModifierFix
import io.androidpoet.composeguard.rules.AnalysisContext
import io.androidpoet.composeguard.rules.ComposableFunctionRule
import io.androidpoet.composeguard.rules.ComposeRuleViolation
import io.androidpoet.composeguard.rules.RuleCategory
import io.androidpoet.composeguard.rules.RuleSeverity
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtLambdaExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtProperty

public class DeferStateReadsRule : ComposableFunctionRule() {

  override val id: String = "DeferStateReads"

  override val name: String = "Defer State Reads"

  override val description: String = """
    Use lambda-based modifiers for frequently changing state to reduce recompositions.
    Deferring state reads postpones evaluation until the layout or draw phase.
  """.trimIndent()

  override val category: RuleCategory = RuleCategory.STATE

  override val severity: RuleSeverity = RuleSeverity.WARNING

  override val enabledByDefault: Boolean = true

  override val documentationUrl: String =
    "https://developer.android.com/develop/ui/compose/performance#defer-reads"

  private val modifiersWithLambdaAlternatives = mapOf(
    "offset" to LambdaAlternative(
      lambdaVersion = "offset { IntOffset(x, y) }",
      paramsToCheck = setOf("x", "y"),
      suggestion = "Use Modifier.offset { IntOffset(x, y) } to defer the read",
    ),
    "padding" to LambdaAlternative(
      lambdaVersion = "padding { PaddingValues(...) }",
      paramsToCheck = setOf("all", "horizontal", "vertical", "start", "top", "end", "bottom"),
      suggestion = "Consider using graphicsLayer or layout modifier for animated padding",
    ),
    "alpha" to LambdaAlternative(
      lambdaVersion = "graphicsLayer { alpha = value }",
      paramsToCheck = setOf("alpha"),
      suggestion = "Use Modifier.graphicsLayer { alpha = value } to defer the read",
    ),
    "rotate" to LambdaAlternative(
      lambdaVersion = "graphicsLayer { rotationZ = degrees }",
      paramsToCheck = setOf("degrees"),
      suggestion = "Use Modifier.graphicsLayer { rotationZ = degrees } to defer the read",
    ),
    "scale" to LambdaAlternative(
      lambdaVersion = "graphicsLayer { scaleX = scale; scaleY = scale }",
      paramsToCheck = setOf("scale", "scaleX", "scaleY"),
      suggestion = "Use Modifier.graphicsLayer { scaleX/scaleY = value } to defer the read",
    ),
    "size" to LambdaAlternative(
      lambdaVersion = "layout { ... }",
      paramsToCheck = setOf("size", "width", "height"),
      suggestion = "Use Modifier.layout { ... } for animated size changes",
    ),
  )

  private val convertibleModifiers = setOf("offset", "alpha", "rotate", "scale")

  private val frequentlyChangingStatePatterns = setOf(
    "animateFloatAsState",
    "animateDpAsState",
    "animateIntAsState",
    "animateOffsetAsState",
    "animateSizeAsState",
    "animateColorAsState",
    "animateValueAsState",
    "Animatable",
    "scrollState",
    "lazyListState",
    "pagerState",
  )

  override fun doAnalyze(
    function: KtNamedFunction,
    context: AnalysisContext,
  ): List<ComposeRuleViolation> {
    val violations = mutableListOf<ComposeRuleViolation>()
    val body = function.bodyExpression ?: function.bodyBlockExpression ?: return emptyList()

    val frequentlyChangingState = findFrequentlyChangingState(body)
    if (frequentlyChangingState.isEmpty()) return emptyList()

    val calls = PsiTreeUtil.findChildrenOfType(body, KtCallExpression::class.java)
    for (call in calls) {
      val modifierName = call.calleeExpression?.text ?: continue
      val alternative = modifiersWithLambdaAlternatives[modifierName] ?: continue
      if (call.lambdaArguments.isNotEmpty()) continue
      if (call.valueArguments.any { it.getArgumentExpression() is KtLambdaExpression }) continue
      val qualified = call.parent as? KtDotQualifiedExpression ?: continue
      if (qualified.selectorExpression != call || !isModifierChain(qualified)) continue
      val args = call.valueArgumentList?.text ?: continue
      if (frequentlyChangingState.none { containsIdentifier(args, it) }) continue

      violations.add(
        createViolation(
          element = call,
          message = "Consider deferring state read in .$modifierName() for better performance",
          tooltip = buildTooltip(modifierName, alternative),
          quickFixes = listOfNotNull(
            UseLambdaModifierFix(modifierName, alternative.lambdaVersion).takeIf { modifierName in convertibleModifiers },
            SuppressComposeRuleFix(id),
          ),
        ),
      )
    }

    return violations
  }

  private fun isModifierChain(expression: KtDotQualifiedExpression): Boolean {
    var current: KtExpression = expression
    while (current is KtDotQualifiedExpression) {
      current = current.receiverExpression
    }
    val base = current.text.substringAfterLast('.')
    return base == "Modifier" || base.endsWith("modifier") || base.endsWith("Modifier")
  }

  private fun findFrequentlyChangingState(body: com.intellij.psi.PsiElement): Set<String> {
    val stateNames = mutableSetOf<String>()

    val properties = PsiTreeUtil.findChildrenOfType(body, KtProperty::class.java)
    for (property in properties) {
      val name = property.name ?: continue
      // Animated state is most often introduced via delegation (`val x by animateFloatAsState(..)`),
      // so consider the delegate expression as well as a plain initializer.
      val initializerText = (property.initializer ?: property.delegateExpression)?.text ?: ""

      // Only trust the initializer: a property is "frequently changing" when it is actually
      // produced by an animation/scroll/derived-state builder. Matching on the property NAME with
      // substrings like "x"/"y" flagged ordinary identifiers (text, index, expanded, maxWidth),
      // which was the dominant false positive for this rule.
      val isAnimatedState = frequentlyChangingStatePatterns.any { pattern ->
        initializerText.contains(pattern, ignoreCase = true)
      }

      if (isAnimatedState) {
        stateNames.add(name)
      }
    }

    return stateNames
  }

  private fun containsIdentifier(text: String, identifier: String): Boolean {
    if (identifier.isEmpty()) return false
    return Regex("(?<![A-Za-z0-9_])" + Regex.escape(identifier) + "(?![A-Za-z0-9_])")
      .containsMatchIn(text)
  }

  private fun buildTooltip(modifierName: String, alternative: LambdaAlternative): String {
    return """
      ${alternative.suggestion}

      Reading state during composition causes recomposition whenever
      the state changes. For frequently changing values (animations,
      scroll offsets), this can cause performance issues.

      Lambda-based modifiers defer the state read to the layout or
      draw phase, skipping unnecessary recompositions.

      ❌ Before (reads during composition):
      Modifier.$modifierName(value.dp)

      ✅ After (defers read to layout phase):
      ${alternative.lambdaVersion}

      Learn more: https://developer.android.com/develop/ui/compose/performance#defer-reads
    """.trimIndent()
  }

  private data class LambdaAlternative(
    val lambdaVersion: String,
    val paramsToCheck: Set<String>,
    val suggestion: String,
  )
}
