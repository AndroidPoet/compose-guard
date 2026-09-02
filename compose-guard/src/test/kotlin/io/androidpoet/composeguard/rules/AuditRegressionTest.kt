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

import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtProperty

class AuditRegressionTest : BasePlatformTestCase() {

  fun test_expressionBodyComposable_isUnitReturning() {
    val fn = function("@Composable fun Label(text: String, modifier: Modifier = Modifier) = Text(text, modifier)", "Label")
    assertTrue(fn.returnsUnit())
    assertEmpty(violations("ComposableNaming", fn))
  }

  fun test_expressionBodyReturningValue_isNotUnitReturning() {
    val fn = function("@Composable fun rememberThing(): Int = remember { 1 }", "rememberThing")
    assertFalse(fn.returnsUnit())
  }

  fun test_eventParameterNaming_irregularPastParticiple() {
    val fn = function("@Composable fun Sheet(onShown: () -> Unit, onSubmitted: () -> Unit, onRead: () -> Unit) {}", "Sheet")
    val v = violations("EventParameterNaming", fn)
    assertEquals(listOf("onShown", "onSubmitted"), v.map { it.element.text.substringBefore(":") })
    assertTrue(v[0].tooltip!!.contains("'onShow'"))
    assertTrue(v[1].tooltip!!.contains("'onSubmit'"))
  }

  fun test_parameterOrdering_trailingRequiredLambdaAfterOptional() {
    val fn = function(
      "@Composable fun Card(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {}",
      "Card",
    )
    assertEmpty(violations("ParameterOrdering", fn))
  }

  fun test_viewModelForwarding_valueConsumedConstructorIsNotForwarding() {
    val fn = function(
      "@Composable fun Screen(viewModel: MyViewModel) { val h = remember { Holder(viewModel) }; Text(h.name) }",
      "Screen",
    )
    assertEmpty(violations("ViewModelForwarding", fn))
  }

  fun test_modifierOrder_clickableBeforeClip_isReported() {
    val fn = function(
      "@Composable fun A(modifier: Modifier = Modifier) { Box(modifier.clickable { }.padding(4.dp).clip(CircleShape)) }",
      "A",
    )
    assertEquals(1, violations("ModifierOrder", fn).count { it.message.contains("ripple") })
    val ok = function(
      "@Composable fun B(modifier: Modifier = Modifier) { Box(modifier.clip(CircleShape).clickable { }) }",
      "B",
    )
    assertEmpty(violations("ModifierOrder", ok))
  }

  fun test_deferStateReads_onlyEagerModifierReadsReported() {
    val fn = function(
      """
        @Composable fun A(modifier: Modifier = Modifier) {
          val scrollState = rememberScrollState()
          Box(modifier.offset(y = scrollState.value.dp))
          Box(modifier.offset { IntOffset(0, scrollState.value) })
        }
      """.trimIndent(),
      "A",
    )
    assertEquals(1, violations("DeferStateReads", fn).size)
  }

  fun test_typeSpecificState_nullableDeclaredTypeIsSkipped() {
    val fn = function(
      "@Composable fun A() { val x: MutableState<Int?> = remember { mutableStateOf(0) }; val y = remember { mutableStateOf(0) } }",
      "A",
    )
    assertEquals(1, violations("TypeSpecificState", fn).size)
  }

  fun test_hoistState_perItemStateInsideItemsIsSkipped() {
    val fn = function(
      """
        @Composable fun A(rows: List<String>, modifier: Modifier = Modifier) {
          LazyColumn(modifier) {
            items(rows) { row ->
              var expanded by remember { mutableStateOf(false) }
              RowItem(row, expanded, onToggle = { expanded = !expanded })
            }
          }
        }
      """.trimIndent(),
      "A",
    )
    assertEmpty(violations("HoistState", fn))
  }

  fun test_compositionLocalNaming_suggestsCapitalisedLocalPrefix() {
    val file = configure("val contentColor = compositionLocalOf { 0 }")
    val prop = PsiTreeUtil.findChildrenOfType(file, KtProperty::class.java).first()
    val v = rule("CompositionLocalNaming").analyzeProperty(prop, AnalysisContext(file))
    assertEquals(1, v.size)
    assertTrue(v[0].tooltip!!.contains("LocalContentColor"))
  }

  fun test_rememberState_insideRememberSaveableIsFine() {
    val fn = function("@Composable fun A() { val s = rememberSaveable { mutableStateOf(0) } }", "A")
    assertEmpty(violations("RememberState", fn))
  }

  fun test_trailingLambda_contentEmitterWithModifier_flagsTrailingEventLambda() {
    val fn = function(
      "@Composable fun MyButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) { Button(onClick, modifier) { Text(text) } }",
      "MyButton",
    )
    assertEquals(1, violations("TrailingLambda", fn).count { it.message.contains("Event handler") })
  }

  private fun rule(id: String): ComposeRule = ComposeRuleRegistry.getRuleById(id)!!

  private fun violations(ruleId: String, fn: KtNamedFunction): List<ComposeRuleViolation> {
    return rule(ruleId).analyzeFunction(fn, AnalysisContext(fn.containingKtFile))
  }

  private fun configure(code: String): KtFile {
    return myFixture.configureByText("Sample.kt", "annotation class Composable\nclass Modifier { companion object : Modifier() }\n$code") as KtFile
  }

  private fun function(code: String, name: String): KtNamedFunction {
    val file = configure(code)
    return PsiTreeUtil.findChildrenOfType(file, KtNamedFunction::class.java).first { it.name == name }
  }
}
