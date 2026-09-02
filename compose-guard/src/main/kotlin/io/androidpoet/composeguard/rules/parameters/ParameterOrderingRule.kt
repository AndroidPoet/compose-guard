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
package io.androidpoet.composeguard.rules.parameters

import io.androidpoet.composeguard.config.ComposeGuardConfig
import io.androidpoet.composeguard.quickfix.ReorderParametersFix
import io.androidpoet.composeguard.quickfix.SuppressComposeRuleFix
import io.androidpoet.composeguard.rules.AnalysisContext
import io.androidpoet.composeguard.rules.ComposableFunctionRule
import io.androidpoet.composeguard.rules.ComposeRuleViolation
import io.androidpoet.composeguard.rules.RuleCategory
import io.androidpoet.composeguard.rules.RuleSeverity
import io.androidpoet.composeguard.rules.containsTopLevelArrow
import io.androidpoet.composeguard.rules.isLambdaTypeText
import io.androidpoet.composeguard.rules.isModifierType
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtParameter

public class ParameterOrderingRule : ComposableFunctionRule() {

  override val id: String = "ParameterOrdering"

  override val name: String = "Parameter Ordering"

  override val description: String = """
    Composable parameters should follow Compose API guidelines.
    Order: required → modifier (first optional) → optionals → content lambda.
  """.trimIndent()

  override val category: RuleCategory = RuleCategory.PARAMETER

  override val severity: RuleSeverity = RuleSeverity.WEAK_WARNING

  override val documentationUrl: String =
    "https://developer.android.com/develop/ui/compose/components"

  override fun doAnalyze(
    function: KtNamedFunction,
    context: AnalysisContext,
  ): List<ComposeRuleViolation> {
    // An override inherits its parameter order from the supertype and cannot reorder it, so the
    // reorder fix is not actionable. ModifierNaming/ModifierRequired/ComposableNaming skip overrides
    // for the same reason.
    if (function.hasModifier(KtTokens.OVERRIDE_KEYWORD)) return emptyList()

    val config = context.config
    val params = function.valueParameters
    if (params.size <= 1) return emptyList()

    val violations = mutableListOf<ComposeRuleViolation>()

    val hasRequiredAfterOptional = checkRequiredBeforeOptional(params, violations, config)

    if (!hasRequiredAfterOptional) {
      checkModifierPosition(params, violations, config)
    }

    checkContentLambdaTrailing(params, violations, config)

    checkStateCallbackPairing(params, violations)

    return violations
  }

  private fun checkRequiredBeforeOptional(
    params: List<KtParameter>,
    violations: MutableList<ComposeRuleViolation>,
    config: ComposeGuardConfig,
  ): Boolean {
    var foundOptional = false
    var hasViolation = false
    for (param in params) {
      val hasDefault = param.hasDefaultValue()
      val isContentLambda = isContentLambda(param, config)

      if (isContentLambda) continue
      if (param == params.last() && !hasDefault && isLambdaType(param, config)) continue
      if (!hasDefault && foundOptional) {
        hasViolation = true
        violations.add(
          createViolation(
            element = param.nameIdentifier ?: param,
            message = "Required parameter '${param.name}' should come before optional parameters",
            tooltip = """
              Compose API guidelines require this parameter order:
              1. Required parameters (no defaults)
              2. Modifier parameter (first optional)
              3. Optional parameters (with defaults)
              4. Content lambda (trailing, if any)

              '${param.name}' has no default value but appears after optional parameters.
            """.trimIndent(),
            quickFixes = listOf(
              ReorderParametersFix("Move '${param.name}' before optional parameters"),
              SuppressComposeRuleFix(id),
            ),
          ),
        )
      }

      if (hasDefault) {
        foundOptional = true
      }
    }
    return hasViolation
  }

  private fun checkModifierPosition(
    params: List<KtParameter>,
    violations: MutableList<ComposeRuleViolation>,
    config: ComposeGuardConfig,
  ) {
    val modifierIndex = params.indexOfFirst { isModifierParam(it, config) }
    if (modifierIndex < 0) return

    val modifierParam = params[modifierIndex]

    if (!modifierParam.hasDefaultValue()) return

    val paramsBeforeModifier = params.take(modifierIndex)
    val optionalBeforeModifier = paramsBeforeModifier.filter { param ->
      param.hasDefaultValue()
    }

    if (optionalBeforeModifier.isNotEmpty()) {
      val wrongParams = optionalBeforeModifier.mapNotNull { it.name }.joinToString(", ")
      violations.add(
        createViolation(
          element = modifierParam.nameIdentifier ?: modifierParam,
          message = "Modifier parameter should be the first optional parameter",
          tooltip = """
            Modifier must be the FIRST optional parameter (right after required params).

            These optional parameters appear before modifier but should come after:
            $wrongParams

            Correct order:
            fun FormField(
                label: String,                      // 1. Required params
                value: String,                      // 1. Required params
                onValueChange: (String) -> Unit,    // 1. Required callback
                modifier: Modifier = Modifier,      // 2. Modifier (FIRST optional)
                isError: Boolean = false,           // 3. Other optional params
                enabled: Boolean = true,
                placeholder: String = ""
            )

            From official guidelines: "Since the modifier is recommended for any
            component and is used often, placing it first ensures that it can be
            set without a named parameter and provides a consistent place for
            this parameter in any component."
          """.trimIndent(),
          quickFixes = listOf(
            ReorderParametersFix("Move '$wrongParams' after modifier"),
            SuppressComposeRuleFix(id),
          ),
        ),
      )
    }
  }

  private fun checkContentLambdaTrailing(
    params: List<KtParameter>,
    violations: MutableList<ComposeRuleViolation>,
    config: ComposeGuardConfig,
  ) {
    if (params.count { isContentLambda(it, config) } != 1) return
    for ((index, param) in params.withIndex()) {
      if (!isContentLambda(param, config)) continue

      val paramsAfter = params.drop(index + 1)
      val wrongParamsAfter = paramsAfter.filter { !isContentLambda(it, config) && !isModifierParam(it, config) }

      if (wrongParamsAfter.isNotEmpty()) {
        violations.add(
          createViolation(
            element = param.nameIdentifier ?: param,
            message = "Content lambda '${param.name}' should be at the end",
            tooltip = """
              Content slot lambdas (@Composable () -> Unit) should be at the
              end of the parameter list for trailing lambda syntax.

              Example:
              fun Card(
                  title: String,
                  modifier: Modifier = Modifier,
                  content: @Composable () -> Unit  // Last for trailing lambda
              )

              Call site: Card("Title") { Text("Content") }
            """.trimIndent(),
            quickFixes = listOf(
              ReorderParametersFix("Move '${param.name}' to trailing position"),
              SuppressComposeRuleFix(id),
            ),
          ),
        )
        break
      }
    }
  }

  private fun checkStateCallbackPairing(
    params: List<KtParameter>,
    violations: MutableList<ComposeRuleViolation>,
  ) {
    val stateCallbackPairs = mapOf(
      "value" to "onValueChange",
      "checked" to "onCheckedChange",
      "selected" to "onSelectedChange",
      "expanded" to "onExpandedChange",
      "text" to "onTextChange",
      "query" to "onQueryChange",
    )

    for ((stateName, callbackName) in stateCallbackPairs) {
      val stateIndex = params.indexOfFirst { it.name == stateName }
      val callbackIndex = params.indexOfFirst { it.name == callbackName }

      if (stateIndex >= 0 && callbackIndex >= 0) {
        if (callbackIndex != stateIndex + 1) {
          violations.add(
            createViolation(
              element = params[callbackIndex].nameIdentifier ?: params[callbackIndex],
              message = "'$callbackName' should immediately follow '$stateName'",
              tooltip = """
                State and callback parameters should be paired together:

                ✅ Correct:
                fun TextField(
                    value: String,
                    onValueChange: (String) -> Unit,  // Right after value
                    ...
                )

                ❌ Wrong:
                fun TextField(
                    value: String,
                    label: String,
                    onValueChange: (String) -> Unit,  // Separated from value
                    ...
                )
              """.trimIndent(),
              quickFixes = listOf(
                ReorderParametersFix("Move '$callbackName' next to '$stateName'"),
                SuppressComposeRuleFix(id),
              ),
            ),
          )
        }
      }
    }
  }

  private fun isContentLambda(param: KtParameter, config: ComposeGuardConfig): Boolean {
    val typeText = param.typeReference?.text ?: return false
    val name = param.name ?: return false

    if (name.startsWith("on") && name.length > 2 && name[2].isUpperCase()) {
      return false
    }

    // The arrow must be at the top level: `List<@Composable () -> Unit>` is a collection OF content
    // lambdas, not itself a content slot, so it must not be forced to trail other parameters.
    return (typeText.contains("@Composable") && typeText.containsTopLevelArrow()) ||
      config.isTreatedAsComposableLambda(typeText)
  }

  private fun isLambdaType(param: KtParameter, config: ComposeGuardConfig): Boolean {
    return param.typeReference?.text?.isLambdaTypeText(config) == true
  }

  private fun isModifierParam(param: KtParameter, config: ComposeGuardConfig): Boolean = param.isModifierType(config)
}
