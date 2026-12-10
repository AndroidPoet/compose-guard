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

import com.intellij.codeInsight.daemon.HighlightDisplayKey
import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.openapi.roots.TestSourcesFilter
import com.intellij.openapi.util.text.StringUtil
import com.intellij.profile.codeInspection.InspectionProjectProfileManager
import com.intellij.psi.PsiElementVisitor
import io.androidpoet.composeguard.rules.AnalysisContext
import io.androidpoet.composeguard.rules.ComposeGuardAnalyzer
import io.androidpoet.composeguard.rules.ComposeRule
import io.androidpoet.composeguard.rules.ComposeRuleRegistry
import io.androidpoet.composeguard.rules.ComposeRuleViolation
import io.androidpoet.composeguard.rules.toHighlightType
import io.androidpoet.composeguard.settings.ComposeGuardSettingsState
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtVisitorVoid

/**
 * One instance per rule: plugin.xml registers this class once for every rule under the short name
 * `ComposeGuard<RuleId>`, so each rule has its own severity, scope and profile entry in
 * Settings | Editor | Inspections. Whether a rule is active at all is still decided by ComposeGuard's
 * own settings and `.editorconfig`; the inspection profile adds severity, scope and an off switch.
 */
public class ComposeGuardInspection : LocalInspectionTool() {

  private val rule: ComposeRule?
    get() = ComposeRuleRegistry.getRuleById(shortName.removePrefix(SHORT_NAME_PREFIX))

  override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor {
    val rule = rule ?: return PsiElementVisitor.EMPTY_VISITOR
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
        ComposeGuardAnalyzer.analyzeFile(file, context, rule).forEach { holder.register(it) }
      }

      override fun visitNamedFunction(function: KtNamedFunction) {
        super.visitNamedFunction(function)
        val violations = if (isOnTheFly) {
          // Every rule's inspection shares the one cached analysis of this function.
          ComposeGuardAnalyzer.functionViolations(function).filter { it.rule === rule }
        } else {
          ComposeGuardAnalyzer.analyzeFunction(function, context, rule)
        }
        violations.forEach { holder.register(it) }
      }

      override fun visitProperty(property: KtProperty) {
        super.visitProperty(property)
        ComposeGuardAnalyzer.analyzeProperty(property, context, rule).forEach { holder.register(it) }
      }

      override fun visitClass(klass: KtClass) {
        super.visitClass(klass)
        ComposeGuardAnalyzer.analyzeClass(klass, context, rule).forEach { holder.register(it) }
      }
    }
  }

  private fun ProblemsHolder.register(violation: ComposeRuleViolation) {
    // The rule's own severity is only the default level in plugin.xml: let the profile decide, unless
    // the rule deliberately reported this finding at a different level.
    val highlightType = if (violation.highlightType == violation.rule.severity.toHighlightType()) {
      ProblemHighlightType.GENERIC_ERROR_OR_WARNING
    } else {
      violation.highlightType
    }
    registerProblem(
      violation.element,
      "[${violation.rule.id}] ${violation.message}",
      highlightType,
      *violation.quickFixes.toTypedArray(),
    )
  }

  override fun getStaticDescription(): String? {
    val rule = rule ?: return null
    val optIn = if (rule.enabledByDefault) {
      ""
    } else {
      "<p>This rule is opt-in: enable it under <b>Settings | Tools | ComposeGuard</b>.</p>"
    }
    val documentation = rule.documentationUrl?.let { "<p><a href=\"$it\">Rule documentation</a></p>" }.orEmpty()
    return "<html><body>${StringUtil.escapeXmlEntities(rule.description)}" +
      "<p>Suppress with <code>@Suppress(\"${rule.id}\")</code>.</p>$optIn$documentation</body></html>"
  }

  public companion object {
    public const val SHORT_NAME_PREFIX: String = "ComposeGuard"

    public fun shortNameFor(rule: ComposeRule): String = SHORT_NAME_PREFIX + rule.id
  }
}

/**
 * Whether the inspection profile reports this violation at its element. The gutter icon, the inlay
 * hint and the project scan ask this so a rule switched off (or scoped away) in
 * Settings | Editor | Inspections disappears from them as well.
 */
internal fun ComposeRuleViolation.isEnabledInProfile(): Boolean {
  if (!element.isValid) return false
  // No key means the tool is not registered (a rule added without a plugin.xml entry): show it.
  val key = HighlightDisplayKey.find(ComposeGuardInspection.shortNameFor(rule)) ?: return true
  return InspectionProjectProfileManager.getInstance(element.project).currentProfile.isToolEnabled(key, element)
}
