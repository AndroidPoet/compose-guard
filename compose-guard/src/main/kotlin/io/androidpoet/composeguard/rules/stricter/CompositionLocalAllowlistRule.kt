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
package io.androidpoet.composeguard.rules.stricter

import io.androidpoet.composeguard.config.matchesIdentifier
import io.androidpoet.composeguard.quickfix.SuppressComposeRuleFix
import io.androidpoet.composeguard.rules.AnalysisContext
import io.androidpoet.composeguard.rules.ComposeRuleViolation
import io.androidpoet.composeguard.rules.PropertyRule
import io.androidpoet.composeguard.rules.RuleCategory
import io.androidpoet.composeguard.rules.RuleSeverity
import io.androidpoet.composeguard.rules.isCompositionLocal
import org.jetbrains.kotlin.psi.KtProperty

public class CompositionLocalAllowlistRule : PropertyRule() {
  override val id: String = "CompositionLocalAllowlist"
  override val name: String = "CompositionLocal Allowlist"
  override val description: String = "Custom CompositionLocals should be avoided unless explicitly allowlisted."
  override val category: RuleCategory = RuleCategory.STRICTER
  override val severity: RuleSeverity = RuleSeverity.WARNING
  override val enabledByDefault: Boolean = false
  override val documentationUrl: String = "https://mrmans0n.github.io/compose-rules/latest/rules/#make-dependencies-explicit"

  override fun shouldAnalyze(property: KtProperty): Boolean = property.isCompositionLocal()

  override fun doAnalyze(property: KtProperty, context: AnalysisContext): List<ComposeRuleViolation> {
    val name = property.name ?: return emptyList()
    if (context.config.allowedCompositionLocals.matchesIdentifier(name)) return emptyList()
    return listOf(
      createViolation(
        element = property.nameIdentifier ?: property,
        message = "CompositionLocal '$name' is not in the allowlist",
        tooltip = """
          CompositionLocals make dependencies implicit and hard to trace. Prefer explicit parameters.

          If '$name' is a deliberate exception, add it to compose_allowed_composition_locals in .editorconfig:
          compose_allowed_composition_locals = $name
        """.trimIndent(),
        quickFixes = listOf(SuppressComposeRuleFix(id)),
      ),
    )
  }
}
