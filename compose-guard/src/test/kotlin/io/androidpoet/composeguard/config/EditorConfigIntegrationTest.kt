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

import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import io.androidpoet.composeguard.rules.AnalysisContext
import io.androidpoet.composeguard.rules.ComposeGuardAnalyzer
import io.androidpoet.composeguard.rules.ComposeRuleRegistry
import io.androidpoet.composeguard.rules.ComposeRuleViolation
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtProperty

class EditorConfigIntegrationTest : BasePlatformTestCase() {

  fun test_noEditorConfig_givesEmptyConfig() {
    val file = configure("@Composable fun A() {}")
    assertEquals(ComposeGuardConfig.EMPTY, AnalysisContext(file).config)
  }

  fun test_allowedComposableName_skipsComposableNaming() {
    editorConfig("compose_allowed_composable_function_names = legacyScreen")
    val file = configure("@Composable fun legacyScreen() { Text(\"x\") }\n@Composable fun otherScreen() { Text(\"x\") }")
    assertEmpty(violations("ComposableNaming", function(file, "legacyScreen")))
    assertEquals(1, violations("ComposableNaming", function(file, "otherScreen")).size)
  }

  fun test_allowedFromM2_skipsMaterial2Import() {
    editorConfig("compose_allowed_from_m2 = androidx.compose.material.Text")
    val file = configure("import androidx.compose.material.Text\nimport androidx.compose.material.Button\n@Composable fun A(modifier: Modifier = Modifier) { Button(modifier) { Text(\"x\") } }")
    val reported = ComposeRuleRegistry.getRuleById("Material2Usage")!!.analyzeElement(file, AnalysisContext(file))
    assertEquals(1, reported.size)
    assertTrue(reported[0].message.contains("Button"))
  }

  fun test_allowedForwarding_skipsViewModelForwarding() {
    editorConfig("compose_allowed_forwarding = LegacyChild")
    val file = configure("@Composable fun Parent(viewModel: MyViewModel, modifier: Modifier = Modifier) { LegacyChild(viewModel); OtherChild(viewModel) }")
    val reported = violations("ViewModelForwarding", function(file, "Parent"))
    assertEquals(1, reported.size)
  }

  fun test_treatAsComposableLambda_makesTypealiasAContentSlot() {
    editorConfig("compose_treat_as_composable_lambda = Slot")
    val file = configure("@Composable fun Card(content: Slot, title: String, modifier: Modifier = Modifier) {}")
    val reported = violations("ParameterOrdering", function(file, "Card"))
    assertTrue(reported.any { it.message.contains("should be at the end") })
  }

  fun test_checkModifiersForVisibility_all_flagsPrivateComposable() {
    editorConfig("compose_check_modifiers_for_visibility = all")
    val file = configure("@Composable private fun Row1(text: String) { Column { Text(text) } }")
    assertEquals(1, violations("ModifierRequired", function(file, "Row1")).size)
  }

  fun test_contentEmittersDenylist_removesEmitter() {
    editorConfig("compose_content_emitters_denylist = Tracker")
    val file = configure("@Composable fun Screen(text: String) { Tracker(text) }")
    assertEmpty(violations("ModifierRequired", function(file, "Screen")))
  }

  fun test_previewNamingStrategy_suffix() {
    editorConfig("compose_preview_naming_strategy = suffix")
    val file = configure("annotation class Preview\n@Preview @Composable private fun PreviewButton() {}")
    val reported = violations("PreviewNaming", function(file, "PreviewButton"))
    assertEquals(1, reported.size)
    assertTrue(reported[0].message.contains("end with"))
  }

  fun test_nestingDepth_enabledAndThresholdFromConfig() {
    editorConfig("compose_composable_nesting_depth_enabled = true\ncompose_composable_nesting_depth_threshold = 2")
    val file = configure("@Composable fun A(modifier: Modifier = Modifier) { Column(modifier) { Row { Box { Text(\"x\") } } } }")
    val reported = ComposeGuardAnalyzer.analyzeFunction(function(file, "A"), AnalysisContext(file))
      .filter { it.rule.id == "ComposableNestingDepth" }
    assertEquals(1, reported.size)
    assertEquals("Box", reported[0].element.text)
  }

  fun test_optInRules_enabledByTheirEditorConfigFlags() {
    editorConfig("compose_missing_non_restartable_composable_enabled = true\ncompose_unnecessary_launched_effect_enabled = true")

    val forced = ComposeGuardConfigService.getInstance(project).configFor(configure("@Composable fun A() {}")).forcedEnabledRuleIds

    assertEquals(setOf("MissingNonRestartableComposable", "UnnecessaryLaunchedEffect"), forced)
  }

  fun test_nestingDepth_disabledByDefault() {
    val file = configure("@Composable fun A(modifier: Modifier = Modifier) { Column(modifier) { Row { Box { Column { Text(\"x\") } } } } }")
    val reported = ComposeGuardAnalyzer.analyzeFunction(function(file, "A"), AnalysisContext(file))
    assertTrue(reported.none { it.rule.id == "ComposableNestingDepth" })
  }

  fun test_compositionLocalAllowlist_flagsUnlistedLocal() {
    editorConfig("compose_allowed_composition_locals = LocalTheme")
    val file = configure("val LocalTheme = compositionLocalOf { 0 }\nval LocalOther = compositionLocalOf { 0 }")
    val rule = ComposeRuleRegistry.getRuleById("CompositionLocalAllowlist")!!
    val props = PsiTreeUtil.findChildrenOfType(file, KtProperty::class.java)
    assertEmpty(rule.analyzeProperty(props.first { it.name == "LocalTheme" }, AnalysisContext(file)))
    assertEquals(1, rule.analyzeProperty(props.first { it.name == "LocalOther" }, AnalysisContext(file)).size)
  }

  fun test_nestedEditorConfig_overridesParentPerKey() {
    myFixture.addFileToProject(".editorconfig", "root = true\n[*.kt]\ncompose_allowed_from_m2 = a.b\ncompose_custom_modifiers = ParentModifier")
    myFixture.addFileToProject("feature/.editorconfig", "[*.kt]\ncompose_custom_modifiers = ChildModifier")
    val file = myFixture.addFileToProject("feature/Sample.kt", "annotation class Composable\n@Composable fun A() {}") as KtFile
    val config = AnalysisContext(file).config
    assertEquals(setOf("ChildModifier"), config.customModifiers)
    assertEquals(setOf("a.b"), config.allowedFromM2)
  }

  private fun editorConfig(body: String) {
    myFixture.addFileToProject(".editorconfig", "root = true\n[*.{kt,kts}]\n$body\n")
  }

  private fun configure(code: String): KtFile {
    return myFixture.configureByText(
      "Sample.kt",
      "annotation class Composable\nclass Modifier { companion object : Modifier() }\n$code",
    ) as KtFile
  }

  private fun function(file: KtFile, name: String): KtNamedFunction =
    PsiTreeUtil.findChildrenOfType(file, KtNamedFunction::class.java).first { it.name == name }

  private fun violations(ruleId: String, fn: KtNamedFunction): List<ComposeRuleViolation> =
    ComposeRuleRegistry.getRuleById(ruleId)!!.analyzeFunction(fn, AnalysisContext(fn.containingKtFile))
}
