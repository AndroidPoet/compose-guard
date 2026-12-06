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
import io.androidpoet.composeguard.inspection.registeredComposeGuardInspections
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNamedFunction

class ComposeGuardAnalyzerTest : BasePlatformTestCase() {

  fun test_nestedComposable_violationsAttributedToInnerFunctionOnly() {
    val file = configure(
      """
        @Composable fun Outer(modifier: Modifier = Modifier) {
          @Composable fun inner() { val s = mutableStateOf(0) }
          Column(modifier) { inner() }
        }
      """.trimIndent(),
    )
    val outer = function(file, "Outer")
    val inner = function(file, "inner")
    val ctx = AnalysisContext(file)
    assertTrue(ComposeGuardAnalyzer.analyzeFunction(outer, ctx).none { it.rule.id == "RememberState" })
    assertTrue(ComposeGuardAnalyzer.analyzeFunction(inner, ctx).any { it.rule.id == "RememberState" })
  }

  fun test_inspection_reportsNestedViolationOnce() {
    myFixture.enableInspections(*registeredComposeGuardInspections().toTypedArray())
    configure(
      """
        @Composable fun Outer(modifier: Modifier = Modifier) {
          @Composable fun inner() { val s = mutableStateOf(0) }
          Column(modifier) { inner() }
        }
      """.trimIndent(),
    )
    val rememberReports = myFixture.doHighlighting().filter { it.description?.contains("[RememberState]") == true }
    assertEquals(1, rememberReports.size)
  }

  fun test_suppressNamedArgumentForm_isHonoured() {
    val file = configure(
      "@Composable @Suppress(names = [\"ModifierRequired\"])\nfun UserCard(name: String) { Column { Text(name) } }",
    )
    val violations = ComposeGuardAnalyzer.analyzeFunction(function(file, "UserCard"), AnalysisContext(file))
    assertTrue(violations.none { it.rule.id == "ModifierRequired" })
  }

  fun test_suppressAll_isHonoured() {
    val file = configure(
      "@Composable @Suppress(\"ALL\")\nfun UserCard(name: String) { Column { Text(name) } }",
    )
    assertEmpty(ComposeGuardAnalyzer.analyzeFunction(function(file, "UserCard"), AnalysisContext(file)))
  }

  fun test_suppressOnEnclosingClass_appliesToMembers() {
    val file = configure(
      """
        @Suppress("ModifierRequired")
        class Screen {
          @Composable fun UserCard(name: String) { Column { Text(name) } }
        }
      """.trimIndent(),
    )
    val violations = ComposeGuardAnalyzer.analyzeFunction(function(file, "UserCard"), AnalysisContext(file))
    assertTrue(violations.none { it.rule.id == "ModifierRequired" })
  }

  fun test_noinspectionCommentWithMultipleIds_isHonoured() {
    val file = configure(
      "// noinspection ComposableNaming, ModifierRequired\n@Composable\nfun userCard(name: String) { Column { Text(name) } }",
    )
    val violations = ComposeGuardAnalyzer.analyzeFunction(function(file, "userCard"), AnalysisContext(file))
    assertTrue(violations.none { it.rule.id == "ModifierRequired" || it.rule.id == "ComposableNaming" })
  }

  fun test_material2_reportedAtFileLevel() {
    val file = configure(
      "import androidx.compose.material.Button\n@Composable fun A(modifier: Modifier = Modifier) { Button(modifier) {} }",
    )
    val ctx = AnalysisContext(file)
    assertTrue(ComposeGuardAnalyzer.analyzeFile(file, ctx).any { it.rule.id == "Material2Usage" })
    assertTrue(ComposeGuardAnalyzer.analyzeFunction(function(file, "A"), ctx).none { it.rule.id == "Material2Usage" })
  }

  private fun configure(code: String): KtFile {
    return myFixture.configureByText("Sample.kt", "annotation class Composable\nclass Modifier { companion object : Modifier() }\n$code") as KtFile
  }

  private fun function(file: KtFile, name: String): KtNamedFunction {
    return PsiTreeUtil.findChildrenOfType(file, KtNamedFunction::class.java).first { it.name == name }
  }
}
