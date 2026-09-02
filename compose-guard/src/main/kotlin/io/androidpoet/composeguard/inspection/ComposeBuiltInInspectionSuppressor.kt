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
package io.androidpoet.composeguard.inspection

import com.intellij.codeInspection.InspectionSuppressor
import com.intellij.codeInspection.SuppressQuickFix
import com.intellij.psi.PsiElement
import io.androidpoet.composeguard.rules.ComposeRuleRegistry
import io.androidpoet.composeguard.settings.ComposeGuardSettingsState

public class ComposeBuiltInInspectionSuppressor : InspectionSuppressor {

  private val suppressedInspections = mapOf(
    "ModifierParameter" to listOf("ModifierRequired", "ModifierDefaultValue", "ModifierNaming"),
    "ComposableModifierFactory" to listOf("ModifierNaming"),

    "ComposableNaming" to listOf("ComposableNaming"),

    "LambdaParameterInRestartableEffect" to listOf("LambdaParameterInEffect"),
    "UnrememberedMutableState" to listOf("RememberState"),
    "AutoboxingStateCreation" to listOf("TypeSpecificState"),
    "FrequentlyChangedStateReadInComposition" to listOf("DeferStateReads"),
    "UnnecessaryComposedModifier" to listOf("AvoidComposed"),
    "ComposableLambdaParameterPosition" to listOf("TrailingLambda"),
  )

  override fun isSuppressedFor(element: PsiElement, toolId: String): Boolean {
    val ruleIds = suppressedInspections[toolId] ?: return false

    val settings = ComposeGuardSettingsState.getInstance()

    if (!settings.suppressBuiltInInspections) {
      return false
    }

    return ruleIds.any { ruleId ->
      val rule = ComposeRuleRegistry.getRuleById(ruleId) ?: return@any false
      settings.isRuleEnabled(ruleId, rule.enabledByDefault)
    }
  }

  override fun getSuppressActions(element: PsiElement?, toolId: String): Array<SuppressQuickFix> {
    return SuppressQuickFix.EMPTY_ARRAY
  }
}
