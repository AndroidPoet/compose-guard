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
package io.androidpoet.composeguard.config

public enum class ModifierVisibilityScope { ONLY_PUBLIC, PUBLIC_AND_INTERNAL, ALL }

public enum class PreviewNamingStrategy { SUFFIX, PREFIX, ANYWHERE }

public data class ComposeGuardConfig(
  val allowedComposableFunctionNames: Set<String> = emptySet(),
  val contentEmitters: Set<String> = emptySet(),
  val contentEmittersDenylist: Set<String> = emptySet(),
  val checkModifiersForVisibility: ModifierVisibilityScope = ModifierVisibilityScope.ONLY_PUBLIC,
  val allowedCompositionLocals: Set<String> = emptySet(),
  val viewModelFactories: Set<String> = emptySet(),
  val allowedStateHolderNames: Set<String> = emptySet(),
  val allowedForwarding: Set<String> = emptySet(),
  val allowedForwardingOfTypes: Set<String> = emptySet(),
  val customModifiers: Set<String> = emptySet(),
  val treatAsLambda: Set<String> = emptySet(),
  val treatAsComposableLambda: Set<String> = emptySet(),
  val allowedFromM2: Set<String> = emptySet(),
  val allowedLambdaParameterNames: Set<String> = emptySet(),
  val modifierMissingIgnoreAnnotated: Set<String> = emptySet(),
  val previewNamingStrategy: PreviewNamingStrategy = PreviewNamingStrategy.ANYWHERE,
  val composableNestingDepthThreshold: Int = DEFAULT_NESTING_DEPTH,
  val forcedEnabledRuleIds: Set<String> = emptySet(),
) {

  public fun isAllowedComposableName(name: String): Boolean = allowedComposableFunctionNames.matchesIdentifier(name)

  public fun isAllowedFromMaterial2(importPath: String): Boolean =
    allowedFromM2.any { importPath == it || importPath.startsWith("$it.") }

  public fun isTreatedAsLambda(typeText: String): Boolean {
    val bare = typeText.removeSuffix("?").trim()
    return bare in treatAsLambda || bare in treatAsComposableLambda
  }

  public fun isTreatedAsComposableLambda(typeText: String): Boolean = typeText.removeSuffix("?").trim() in treatAsComposableLambda

  public companion object {
    public const val DEFAULT_NESTING_DEPTH: Int = 3

    public val EMPTY: ComposeGuardConfig = ComposeGuardConfig()

    public fun parse(editorConfigText: String): ComposeGuardConfig = fromProperties(EditorConfigParser.parse(editorConfigText).properties)

    public fun fromProperties(properties: Map<String, String>): ComposeGuardConfig {
      fun list(vararg keys: String): Set<String> = keys.asSequence()
        .mapNotNull { properties[it] }
        .flatMap { it.split(',').asSequence() }
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toSet()

      fun flag(key: String): Boolean = properties[key]?.trim().equals("true", ignoreCase = true)

      val forced = buildSet {
        if (flag("compose_disallow_material2")) add("Material2Usage")
        if (flag("compose_disallow_unstable_collections")) add("UnstableCollections")
        if (flag("compose_preview_naming_enabled")) add("PreviewNaming")
        if (flag("compose_composable_nesting_depth_enabled")) add("ComposableNestingDepth")
        if (flag("compose_missing_non_restartable_composable_enabled")) add("MissingNonRestartableComposable")
        if (flag("compose_unnecessary_launched_effect_enabled")) add("UnnecessaryLaunchedEffect")
      }

      return ComposeGuardConfig(
        allowedComposableFunctionNames = list("compose_allowed_composable_function_names"),
        contentEmitters = list("compose_content_emitters", "compose_emitters"),
        contentEmittersDenylist = list("compose_content_emitters_denylist"),
        checkModifiersForVisibility = when (properties["compose_check_modifiers_for_visibility"]?.trim()?.lowercase()) {
          "public_and_internal" -> ModifierVisibilityScope.PUBLIC_AND_INTERNAL
          "all" -> ModifierVisibilityScope.ALL
          else -> ModifierVisibilityScope.ONLY_PUBLIC
        },
        allowedCompositionLocals = list("compose_allowed_composition_locals"),
        viewModelFactories = list("compose_view_model_factories"),
        allowedStateHolderNames = list("compose_allowed_state_holder_names"),
        allowedForwarding = list("compose_allowed_forwarding"),
        allowedForwardingOfTypes = list("compose_allowed_forwarding_of_types"),
        customModifiers = list("compose_custom_modifiers"),
        treatAsLambda = list("compose_treat_as_lambda"),
        treatAsComposableLambda = list("compose_treat_as_composable_lambda"),
        allowedFromM2 = list("compose_allowed_from_m2"),
        allowedLambdaParameterNames = list("compose_allowed_lambda_parameter_names"),
        modifierMissingIgnoreAnnotated = list("compose_modifier_missing_ignore_annotated"),
        previewNamingStrategy = when (properties["compose_preview_naming_strategy"]?.trim()?.lowercase()) {
          "suffix" -> PreviewNamingStrategy.SUFFIX
          "prefix" -> PreviewNamingStrategy.PREFIX
          else -> PreviewNamingStrategy.ANYWHERE
        },
        composableNestingDepthThreshold = properties["compose_composable_nesting_depth_threshold"]?.trim()?.toIntOrNull()
          ?.takeIf { it > 0 } ?: DEFAULT_NESTING_DEPTH,
        forcedEnabledRuleIds = forced,
      )
    }
  }
}

private val regexMetaCharacters = setOf('*', '+', '?', '[', ']', '(', ')', '{', '}', '|', '^', '$', '\\')

public fun Collection<String>.matchesIdentifier(name: String): Boolean = any { pattern ->
  pattern == name ||
    (pattern.any { it in regexMetaCharacters } && runCatching { Regex(pattern).matches(name) }.getOrDefault(false))
}
