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
package io.androidpoet.composeguard.rules

import io.androidpoet.composeguard.rules.composables.ComponentDefaultsVisibilityRule
import io.androidpoet.composeguard.rules.composables.ComposableNestingDepthRule
import io.androidpoet.composeguard.rules.composables.ConditionHoistRule
import io.androidpoet.composeguard.rules.composables.ContentEmissionRule
import io.androidpoet.composeguard.rules.composables.ContentSlotReusedRule
import io.androidpoet.composeguard.rules.composables.EffectKeysRule
import io.androidpoet.composeguard.rules.composables.InvalidReadOnlyComposableRule
import io.androidpoet.composeguard.rules.composables.LazyListContentTypeRule
import io.androidpoet.composeguard.rules.composables.LazyListMissingKeyRule
import io.androidpoet.composeguard.rules.composables.MissingNonRestartableComposableRule
import io.androidpoet.composeguard.rules.composables.MissingReadOnlyComposableRule
import io.androidpoet.composeguard.rules.composables.MovableContentRule
import io.androidpoet.composeguard.rules.composables.MultipleContentRule
import io.androidpoet.composeguard.rules.composables.PreviewVisibilityRule
import io.androidpoet.composeguard.rules.composables.UnnecessaryComposableRule
import io.androidpoet.composeguard.rules.effects.LambdaParameterInEffectRule
import io.androidpoet.composeguard.rules.effects.UnnecessaryLaunchedEffectRule
import io.androidpoet.composeguard.rules.modifiers.AvoidComposedRule
import io.androidpoet.composeguard.rules.modifiers.ModifierDefaultValueRule
import io.androidpoet.composeguard.rules.modifiers.ModifierForwardedToEveryBranchRule
import io.androidpoet.composeguard.rules.modifiers.ModifierNamingRule
import io.androidpoet.composeguard.rules.modifiers.ModifierOrderRule
import io.androidpoet.composeguard.rules.modifiers.ModifierRequiredRule
import io.androidpoet.composeguard.rules.modifiers.ModifierReuseRule
import io.androidpoet.composeguard.rules.modifiers.ModifierTopMostRule
import io.androidpoet.composeguard.rules.naming.ComposableAnnotationNamingRule
import io.androidpoet.composeguard.rules.naming.ComposableNamingRule
import io.androidpoet.composeguard.rules.naming.CompositionLocalNamingRule
import io.androidpoet.composeguard.rules.naming.EventParameterNamingRule
import io.androidpoet.composeguard.rules.naming.MultipreviewNamingRule
import io.androidpoet.composeguard.rules.naming.PreviewNamingRule
import io.androidpoet.composeguard.rules.parameters.ExplicitDependenciesRule
import io.androidpoet.composeguard.rules.parameters.MutableParameterRule
import io.androidpoet.composeguard.rules.parameters.ParameterOrderingRule
import io.androidpoet.composeguard.rules.parameters.TrailingLambdaRule
import io.androidpoet.composeguard.rules.parameters.ViewModelForwardingRule
import io.androidpoet.composeguard.rules.performance.DeferStateReadsRule
import io.androidpoet.composeguard.rules.state.ComputedStateNeverEqualPolicyRule
import io.androidpoet.composeguard.rules.state.ComputedStateWriteRule
import io.androidpoet.composeguard.rules.state.DerivedStateOfCandidateRule
import io.androidpoet.composeguard.rules.state.FrequentRecompositionRule
import io.androidpoet.composeguard.rules.state.HoistStateRule
import io.androidpoet.composeguard.rules.state.MutableStateParameterRule
import io.androidpoet.composeguard.rules.state.RememberStateRule
import io.androidpoet.composeguard.rules.state.StaleRememberUpdatedStateRule
import io.androidpoet.composeguard.rules.state.StateParameterRule
import io.androidpoet.composeguard.rules.state.TypeSpecificStateRule
import io.androidpoet.composeguard.rules.state.VarsWithoutStateBackingRule
import io.androidpoet.composeguard.rules.stricter.CompositionLocalAllowlistRule
import io.androidpoet.composeguard.rules.stricter.Material2Rule
import io.androidpoet.composeguard.rules.stricter.UnstableCollectionsRule
import io.androidpoet.composeguard.settings.ComposeGuardSettingsState

public object ComposeRuleRegistry {

  private val rules = mutableListOf<ComposeRule>()

  init {
    register(ComposableNamingRule())

    register(ModifierRequiredRule())
    register(ModifierDefaultValueRule())
    register(ModifierNamingRule())
    register(ModifierTopMostRule())
    register(ModifierReuseRule())

    register(RememberStateRule())
    register(TypeSpecificStateRule())
    register(DerivedStateOfCandidateRule())
    register(FrequentRecompositionRule())
    register(DeferStateReadsRule())

    register(ParameterOrderingRule())
    register(TrailingLambdaRule())
    register(MutableParameterRule())
    register(MutableStateParameterRule())
    register(ExplicitDependenciesRule())
    register(ViewModelForwardingRule())

    register(CompositionLocalNamingRule())
    register(MultipreviewNamingRule())
    register(PreviewNamingRule())
    register(ComposableAnnotationNamingRule())
    register(EventParameterNamingRule())

    register(ContentEmissionRule())
    register(MultipleContentRule())
    register(ContentSlotReusedRule())
    register(EffectKeysRule())
    register(LambdaParameterInEffectRule())
    register(MovableContentRule())
    register(PreviewVisibilityRule())
    register(ComponentDefaultsVisibilityRule())
    register(LazyListContentTypeRule())
    register(LazyListMissingKeyRule())
    register(ComposableNestingDepthRule())

    register(ModifierOrderRule())
    register(AvoidComposedRule())
    register(HoistStateRule())

    register(Material2Rule())
    register(UnstableCollectionsRule())
    register(CompositionLocalAllowlistRule())

    register(StateParameterRule())
    register(VarsWithoutStateBackingRule())
    register(StaleRememberUpdatedStateRule())
    register(ComputedStateNeverEqualPolicyRule())
    register(ComputedStateWriteRule())
    register(ModifierForwardedToEveryBranchRule())
    register(ConditionHoistRule())
    register(InvalidReadOnlyComposableRule())
    register(MissingReadOnlyComposableRule())
    register(UnnecessaryComposableRule())
    register(MissingNonRestartableComposableRule())
    register(UnnecessaryLaunchedEffectRule())
  }

  public fun register(rule: ComposeRule) {
    rules.add(rule)
  }

  public fun getAllRules(): List<ComposeRule> {
    return rules.toList()
  }

  public fun getEnabledRules(): List<ComposeRule> {
    val settings = ComposeGuardSettingsState.getInstance()
    return rules.filter { rule ->
      settings.isRuleEnabled(rule.id, rule.enabledByDefault)
    }
  }

  public fun getRulesByCategory(category: RuleCategory): List<ComposeRule> {
    return rules.filter { it.category == category }
  }

  public fun getRuleById(id: String): ComposeRule? {
    return rules.find { it.id == id }
  }

  public fun getRulesByCategories(): Map<RuleCategory, List<ComposeRule>> {
    return rules.groupBy { it.category }
  }

  public fun getRuleCount(): Int = rules.size

  public fun getEnabledRuleCount(): Int = getEnabledRules().size
}
