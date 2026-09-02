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
package io.androidpoet.composeguard.quickfix

import com.intellij.codeInspection.InspectionManager
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import io.androidpoet.composeguard.rules.AnalysisContext
import io.androidpoet.composeguard.rules.ComposeGuardAnalyzer
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNamedFunction

class SuppressComposeRuleInFileFixBehaviorTest : BasePlatformTestCase() {

  fun test_addsFileAnnotationWhenNonePresent() {
    val text = apply("package demo\n\nannotation class Composable\n@Composable fun userCard() {}")
    assertTrue(text, text.startsWith("@file:Suppress(\"ComposableNaming\")\n"))
    assertTrue(text, text.contains("package demo"))
  }

  fun test_extendsExistingFileSuppress() {
    val text = apply("@file:Suppress(\"unused\")\npackage demo\n\nannotation class Composable\n@Composable fun userCard() {}")
    assertTrue(text, text.contains("@file:Suppress(\"unused\", \"ComposableNaming\")"))
    assertEquals(1, Regex("@file:Suppress").findAll(text).count())
  }

  fun test_fileLevelSuppressSilencesRuleAndFixIsOffered() {
    val file = myFixture.configureByText(
      "Sample.kt",
      "@file:Suppress(\"ComposableNaming\")\nannotation class Composable\n@Composable fun userCard() { Column { Text(\"x\") } }",
    ) as KtFile
    val fn = PsiTreeUtil.findChildrenOfType(file, KtNamedFunction::class.java).first { it.name == "userCard" }
    val violations = ComposeGuardAnalyzer.analyzeFunction(fn, AnalysisContext(file))
    assertTrue(violations.none { it.rule.id == "ComposableNaming" })
    val modifierViolation = violations.first { it.rule.id == "ModifierRequired" }
    assertTrue(modifierViolation.quickFixes.any { it is SuppressComposeRuleInFileFix })
  }

  private fun apply(code: String): String {
    val file = myFixture.configureByText("Sample.kt", code) as KtFile
    val fn = PsiTreeUtil.findChildrenOfType(file, KtNamedFunction::class.java).first { it.name == "userCard" }
    val descriptor = InspectionManager.getInstance(project).createProblemDescriptor(
      fn.nameIdentifier ?: fn,
      "test",
      arrayOf(SuppressComposeRuleInFileFix("ComposableNaming")),
      ProblemHighlightType.WARNING,
      true,
      false,
    )
    WriteCommandAction.runWriteCommandAction(project) {
      SuppressComposeRuleInFileFix("ComposableNaming").applyFix(project, descriptor)
    }
    return file.text
  }
}
