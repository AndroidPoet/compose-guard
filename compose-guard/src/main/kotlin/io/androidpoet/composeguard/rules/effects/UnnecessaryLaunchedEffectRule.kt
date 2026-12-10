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
package io.androidpoet.composeguard.rules.effects

import com.intellij.psi.JavaPsiFacade
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiMethod
import com.intellij.psi.util.PsiTreeUtil
import io.androidpoet.composeguard.quickfix.SuppressComposeRuleFix
import io.androidpoet.composeguard.rules.AnalysisContext
import io.androidpoet.composeguard.rules.ComposableFunctionRule
import io.androidpoet.composeguard.rules.ComposeRuleViolation
import io.androidpoet.composeguard.rules.RuleCategory
import io.androidpoet.composeguard.rules.RuleSeverity
import io.androidpoet.composeguard.rules.resolveTarget
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtLambdaExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtSimpleNameExpression
import org.jetbrains.kotlin.psi.KtThisExpression

public class UnnecessaryLaunchedEffectRule : ComposableFunctionRule() {

  override val id: String = "UnnecessaryLaunchedEffect"

  override val name: String = "Avoid Unnecessary LaunchedEffect"

  override val description: String = """
    LaunchedEffect launches a coroutine. When its block only calls non-suspending
    functions, a keyed SideEffect (Compose Runtime 1.12+) does the same without one.
  """.trimIndent()

  override val category: RuleCategory = RuleCategory.COMPOSABLE

  override val severity: RuleSeverity = RuleSeverity.WEAK_WARNING

  // SideEffect runs on the apply dispatcher rather than in a coroutine, which matters to some
  // non-suspending APIs. The swap needs a human look: opt-in.
  override val enabledByDefault: Boolean = false

  override val documentationUrl: String =
    "https://mrmans0n.github.io/compose-rules/latest/rules/#avoid-unnecessary-launchedeffect"

  // Non-suspending, but they rely on the timing of the coroutine LaunchedEffect starts.
  private val schedulingSensitiveCalls = setOf("requestFocus", "freeFocus", "captureFocus")
  private val coroutineScopeMembers = setOf("coroutineContext", "isActive", "cancel", "ensureActive")

  override fun doAnalyze(
    function: KtNamedFunction,
    context: AnalysisContext,
  ): List<ComposeRuleViolation> {
    val body = function.bodyExpression ?: return emptyList()
    val effects = PsiTreeUtil.findChildrenOfType(body, KtCallExpression::class.java)
      .filter { it.calleeExpression?.text == "LaunchedEffect" }
    if (effects.isEmpty() || !keyedSideEffectAvailable(function)) return emptyList()

    return effects.filter { it.needsNoCoroutine() }.map { effect ->
      createViolation(
        element = effect.calleeExpression ?: effect,
        message = "Nothing in this LaunchedEffect suspends; a keyed SideEffect avoids the coroutine",
        tooltip = """
          Change:
            LaunchedEffect(key) { tracker.track(key) }

          To:
            SideEffect(key) { tracker.track(key) }

          Keep LaunchedEffect if the call depends on running inside the coroutine.
        """.trimIndent(),
        quickFixes = listOf(SuppressComposeRuleFix(id)),
      )
    }
  }

  private fun KtCallExpression.needsNoCoroutine(): Boolean {
    val block = lambdaArguments.singleOrNull()?.getLambdaExpression()?.bodyExpression ?: return false
    if (valueArgumentList?.arguments.isNullOrEmpty()) return false
    val calls = PsiTreeUtil.findChildrenOfType(block, KtCallExpression::class.java)
    if (calls.isEmpty()) return false
    // A nested lambda may be a suspending block (collect { }, withContext { }) or hold the scope.
    if (PsiTreeUtil.findChildOfType(block, KtLambdaExpression::class.java) != null) return false
    if (PsiTreeUtil.findChildOfType(block, KtThisExpression::class.java) != null) return false
    val names = PsiTreeUtil.findChildrenOfType(block, KtSimpleNameExpression::class.java)
    if (names.any { it.getReferencedName() in coroutineScopeMembers }) return false
    return calls.all { it.isPlainCall() }
  }

  /** Resolved, not suspending, and not an extension on the coroutine scope (launch, async). */
  private fun KtCallExpression.isPlainCall(): Boolean {
    if (calleeExpression?.text in schedulingSensitiveCalls) return false
    return when (val target = resolveTarget()) {
      is KtNamedFunction ->
        !target.hasModifier(KtTokens.SUSPEND_KEYWORD) &&
          target.receiverTypeReference?.text?.contains("CoroutineScope") != true
      is KtParameter -> target.typeReference?.text?.contains("suspend") == false
      is KtProperty -> target.typeReference?.text?.contains("suspend") == false
      is PsiMethod -> true
      else -> false
    }
  }

  /** The keyed `SideEffect(key, effect)` overload compiles to a method with more than three parameters. */
  private fun keyedSideEffectAvailable(context: PsiElement): Boolean {
    val effects = JavaPsiFacade.getInstance(context.project)
      .findClass("androidx.compose.runtime.EffectsKt", context.resolveScope) ?: return false
    return effects.findMethodsByName("SideEffect", false).any { it.parameterList.parametersCount > 3 }
  }
}
