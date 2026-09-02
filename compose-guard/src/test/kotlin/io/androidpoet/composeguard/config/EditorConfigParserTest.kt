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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EditorConfigParserTest {

  @Test
  fun parsesComposeKeysFromKotlinSections() {
    val result = EditorConfigParser.parse(
      """
        root = true

        [*.java]
        compose_allowed_from_m2 = ignored.for.java

        [*.{kt,kts}]
        compose_allowed_from_m2 = androidx.compose.material.icons, androidx.compose.material.Text
        compose_check_modifiers_for_visibility: public_and_internal
        ; a comment
        # another comment
      """.trimIndent(),
    )
    assertTrue(result.isRoot)
    assertEquals("androidx.compose.material.icons, androidx.compose.material.Text", result.properties["compose_allowed_from_m2"])
    assertEquals("public_and_internal", result.properties["compose_check_modifiers_for_visibility"])
  }

  @Test
  fun rootOnlyCountsInPreamble() {
    val result = EditorConfigParser.parse("[*]\nroot = true\ncompose_emitters = Foo")
    assertFalse(result.isRoot)
    assertEquals("Foo", result.properties["compose_emitters"])
  }

  @Test
  fun configMapsEveryKey() {
    val config = ComposeGuardConfig.parse(
      """
        [*.kt]
        compose_allowed_composable_function_names = fooBar, ^legacy.*
        compose_content_emitters = MyDesignText
        compose_content_emitters_denylist = NoOpBox
        compose_check_modifiers_for_visibility = all
        compose_allowed_composition_locals = LocalTheme
        compose_view_model_factories = myViewModel
        compose_allowed_state_holder_names = .*Presenter
        compose_allowed_forwarding = Legacy.*
        compose_allowed_forwarding_of_types = SharedViewModel
        compose_custom_modifiers = GlanceModifier
        compose_treat_as_lambda = MyLambda
        compose_treat_as_composable_lambda = Slot
        compose_allowed_from_m2 = androidx.compose.material.Text
        compose_allowed_lambda_parameter_names = onSubmitted
        compose_modifier_missing_ignore_annotated = Screen
        compose_preview_naming_strategy = prefix
        compose_composable_nesting_depth_threshold = 5
        compose_disallow_material2 = true
        compose_composable_nesting_depth_enabled = true
      """.trimIndent(),
    )
    assertTrue(config.isAllowedComposableName("fooBar"))
    assertTrue(config.isAllowedComposableName("legacyThing"))
    assertFalse(config.isAllowedComposableName("other"))
    assertEquals(setOf("MyDesignText"), config.contentEmitters)
    assertEquals(setOf("NoOpBox"), config.contentEmittersDenylist)
    assertEquals(ModifierVisibilityScope.ALL, config.checkModifiersForVisibility)
    assertEquals(setOf("LocalTheme"), config.allowedCompositionLocals)
    assertEquals(setOf("myViewModel"), config.viewModelFactories)
    assertTrue(config.allowedStateHolderNames.matchesIdentifier("LoginPresenter"))
    assertTrue(config.allowedForwarding.matchesIdentifier("LegacyScreen"))
    assertEquals(setOf("SharedViewModel"), config.allowedForwardingOfTypes)
    assertEquals(setOf("GlanceModifier"), config.customModifiers)
    assertTrue(config.isTreatedAsLambda("MyLambda?"))
    assertTrue(config.isTreatedAsComposableLambda("Slot"))
    assertTrue(config.isAllowedFromMaterial2("androidx.compose.material.Text"))
    assertFalse(config.isAllowedFromMaterial2("androidx.compose.material.Button"))
    assertEquals(setOf("onSubmitted"), config.allowedLambdaParameterNames)
    assertEquals(setOf("Screen"), config.modifierMissingIgnoreAnnotated)
    assertEquals(PreviewNamingStrategy.PREFIX, config.previewNamingStrategy)
    assertEquals(5, config.composableNestingDepthThreshold)
    assertEquals(setOf("Material2Usage", "ComposableNestingDepth"), config.forcedEnabledRuleIds)
  }

  @Test
  fun emptyTextGivesDefaults() {
    assertEquals(ComposeGuardConfig.EMPTY, ComposeGuardConfig.parse(""))
  }
}
