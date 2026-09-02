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

import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.openapi.roots.TestSourcesFilter
import com.intellij.psi.PsiElementVisitor
import io.androidpoet.composeguard.rules.AnalysisContext
import io.androidpoet.composeguard.rules.ComposeGuardAnalyzer
import io.androidpoet.composeguard.rules.ComposeRuleViolation
import io.androidpoet.composeguard.settings.ComposeGuardSettingsState
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtVisitorVoid

public class ComposeGuardInspection : LocalInspectionTool() {

  override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor {
    val file = holder.file as? KtFile ?: return PsiElementVisitor.EMPTY_VISITOR
    val virtualFile = file.virtualFile
    if (virtualFile != null &&
      !ComposeGuardSettingsState.getInstance().analyzeTestSources &&
      TestSourcesFilter.isTestSources(virtualFile, file.project)
    ) {
      return PsiElementVisitor.EMPTY_VISITOR
    }
    val context = AnalysisContext(file, isOnTheFly)

    return object : KtVisitorVoid() {
      override fun visitKtFile(file: KtFile) {
        super.visitKtFile(file)
        ComposeGuardAnalyzer.analyzeFile(file, context).forEach { holder.register(it) }
      }

      override fun visitNamedFunction(function: KtNamedFunction) {
        super.visitNamedFunction(function)
        val violations = if (isOnTheFly) {
          ComposeGuardAnalyzer.functionViolations(function)
        } else {
          ComposeGuardAnalyzer.analyzeFunction(function, context)
        }
        violations.forEach { holder.register(it) }
      }

      override fun visitProperty(property: KtProperty) {
        super.visitProperty(property)
        ComposeGuardAnalyzer.analyzeProperty(property, context).forEach { holder.register(it) }
      }

      override fun visitClass(klass: KtClass) {
        super.visitClass(klass)
        ComposeGuardAnalyzer.analyzeClass(klass, context).forEach { holder.register(it) }
      }
    }
  }

  private fun ProblemsHolder.register(violation: ComposeRuleViolation) {
    registerProblem(
      violation.element,
      "[${violation.rule.id}] ${violation.message}",
      violation.highlightType,
      *violation.quickFixes.toTypedArray(),
    )
  }

  override fun getDisplayName(): String = "Compose Rules"

  override fun getGroupDisplayName(): String = "Compose"

  override fun getShortName(): String = "ComposeGuard"

  override fun isEnabledByDefault(): Boolean = true
}
