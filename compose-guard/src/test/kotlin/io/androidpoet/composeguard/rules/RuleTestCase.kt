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

import com.intellij.codeInspection.InspectionManager
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNamedFunction

/** Runs one rule over a snippet. Declarations a rule must resolve are written into the snippet. */
abstract class RuleTestCase : BasePlatformTestCase() {

  protected fun function(name: String, code: String): KtNamedFunction {
    val file = myFixture.configureByText("Sample.kt", code.trimIndent()) as KtFile
    return PsiTreeUtil.findChildrenOfType(file, KtNamedFunction::class.java).first { it.name == name }
  }

  protected fun ComposeRule.violationsIn(name: String, code: String): List<ComposeRuleViolation> {
    val function = function(name, code)
    return analyzeFunction(function, AnalysisContext(function.containingKtFile))
  }

  protected fun ComposeRule.violationsInFile(code: String): List<ComposeRuleViolation> {
    val file = myFixture.configureByText("Sample.kt", code.trimIndent()) as KtFile
    return analyzeElement(file, AnalysisContext(file))
  }

  /** Applies the first quick fix of [violation] and returns the file text without whitespace. */
  protected fun applyFirstFix(violation: ComposeRuleViolation): String {
    val fix = violation.quickFixes.first()
    val descriptor = InspectionManager.getInstance(project)
      .createProblemDescriptor(violation.element, "test", arrayOf(fix), ProblemHighlightType.WARNING, true, false)
    WriteCommandAction.runWriteCommandAction(project) { fix.applyFix(project, descriptor) }
    val error = PsiTreeUtil.findChildOfType(myFixture.file, PsiErrorElement::class.java)
    assertNull("Quick fix produced a syntax error in:\n${myFixture.file.text}", error)
    return myFixture.file.text.replace(Regex("\\s+"), "")
  }
}
