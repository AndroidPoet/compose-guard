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
package io.androidpoet.composeguard.linemarker

import com.intellij.codeInsight.daemon.LineMarkerInfo
import com.intellij.codeInsight.daemon.LineMarkerProvider
import com.intellij.openapi.editor.markup.GutterIconRenderer
import com.intellij.openapi.wm.ToolWindowManager
import com.intellij.psi.PsiElement
import com.intellij.ui.JBColor
import com.intellij.util.ui.ColorIcon
import com.intellij.util.ui.JBUI
import io.androidpoet.composeguard.inspection.isEnabledInProfile
import io.androidpoet.composeguard.rules.ComposeGuardAnalyzer
import io.androidpoet.composeguard.rules.ComposeRuleViolation
import io.androidpoet.composeguard.rules.RuleSeverity
import io.androidpoet.composeguard.rules.isComposable
import io.androidpoet.composeguard.settings.ComposeGuardSettingsState
import org.jetbrains.kotlin.psi.KtNamedFunction
import java.awt.Color
import javax.swing.Icon

public class ComposeGuardLineMarkerProvider : LineMarkerProvider {

  private val settings: ComposeGuardSettingsState
    get() = ComposeGuardSettingsState.getInstance()

  public override fun getLineMarkerInfo(element: PsiElement): LineMarkerInfo<*>? = null

  public override fun collectSlowLineMarkers(
    elements: MutableList<out PsiElement>,
    result: MutableCollection<in LineMarkerInfo<*>>,
  ) {
    if (!settings.showRuleGutterIcons) return
    for (element in elements) {
      val function = element.parent as? KtNamedFunction ?: continue
      if (element != function.nameIdentifier || !function.isComposable()) continue
      val violations = ComposeGuardAnalyzer.functionViolations(function).filter { it.isEnabledInProfile() }
      if (violations.isEmpty()) continue
      val tooltip = buildTooltip(violations)
      result.add(
        LineMarkerInfo(
          element,
          element.textRange,
          getIcon(violations),
          { tooltip },
          { _, target -> openStatisticsToolWindow(target) },
          GutterIconRenderer.Alignment.RIGHT,
          { "ComposeGuard violations" },
        ),
      )
    }
  }

  private fun openStatisticsToolWindow(element: PsiElement) {
    ToolWindowManager.getInstance(element.project).getToolWindow("ComposeGuard")?.show()
  }

  private fun getIcon(violations: List<ComposeRuleViolation>): Icon {
    val hasError = violations.any { it.rule.severity == RuleSeverity.ERROR }
    val hasWarning = violations.any { it.rule.severity == RuleSeverity.WARNING }
    val hasWeakWarning = violations.any { it.rule.severity == RuleSeverity.WEAK_WARNING }

    val color = when {
      hasError -> ERROR_COLOR
      hasWarning -> WARNING_COLOR
      hasWeakWarning -> WEAK_WARNING_COLOR
      else -> INFO_COLOR
    }

    return ColorIcon(JBUI.scale(10), color)
  }

  private fun buildTooltip(violations: List<ComposeRuleViolation>): String {
    return buildString {
      append("<html><body>")
      append("<b>Compose Rules: ${violations.size} violation(s)</b><br/><br/>")

      val byCategory = violations.groupBy { it.rule.category }

      for ((category, categoryViolations) in byCategory) {
        append("<b>${category.displayName}:</b><br/>")
        for (violation in categoryViolations.take(5)) {
          val icon = when (violation.rule.severity) {
            RuleSeverity.ERROR -> "❌"
            RuleSeverity.WARNING -> "⚠️"
            RuleSeverity.WEAK_WARNING -> "💡"
            RuleSeverity.INFO -> "ℹ️"
          }
          append("$icon ${violation.rule.name}<br/>")
        }
        if (categoryViolations.size > 5) {
          append("... and ${categoryViolations.size - 5} more<br/>")
        }
        append("<br/>")
      }

      append("<i>Click to open the ComposeGuard tool window</i>")
      append("</body></html>")
    }
  }

  private companion object {
    private val ERROR_COLOR = JBColor(
      Color(232, 104, 74),
      Color(232, 104, 74),
    )
    private val WARNING_COLOR = JBColor(
      Color(240, 198, 116),
      Color(240, 198, 116),
    )
    private val WEAK_WARNING_COLOR = JBColor(
      Color(174, 174, 174),
      Color(174, 174, 174),
    )
    private val INFO_COLOR = JBColor(
      Color(95, 184, 101),
      Color(95, 184, 101),
    )
  }
}
