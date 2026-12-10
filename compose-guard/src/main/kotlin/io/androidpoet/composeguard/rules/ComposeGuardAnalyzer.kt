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

import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.psi.PsiElement
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import com.intellij.psi.util.PsiModificationTracker
import com.intellij.psi.util.PsiTreeUtil
import io.androidpoet.composeguard.config.ComposeGuardConfigService
import io.androidpoet.composeguard.quickfix.SuppressComposeRuleInFileFix
import io.androidpoet.composeguard.settings.ComposeGuardSettingsState
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtProperty

public object ComposeGuardAnalyzer {

  private val log = logger<ComposeGuardAnalyzer>()

  public fun functionViolations(function: KtNamedFunction): List<ComposeRuleViolation> {
    return CachedValuesManager.getCachedValue(function) {
      val context = AnalysisContext(function.containingKtFile, isOnTheFly = true)
      CachedValueProvider.Result.create(
        analyzeFunction(function, context),
        PsiModificationTracker.MODIFICATION_COUNT,
        ComposeGuardSettingsState.getInstance().modificationTracker,
        ComposeGuardConfigService.getInstance(function.project).modificationTracker,
      )
    }
  }

  /** With [only], runs that single rule instead of every enabled one. */
  public fun analyzeFunction(
    function: KtNamedFunction,
    context: AnalysisContext,
    only: ComposeRule? = null,
  ): List<ComposeRuleViolation> {
    val isComposable = function.isComposable()
    val violations = mutableListOf<ComposeRuleViolation>()
    for (rule in enabledRules(context, only)) {
      val runsOnAnyFunction = rule is AnyFunctionRule && !rule.requiresComposable
      if (!runsOnAnyFunction && !isComposable) continue
      for (violation in runRule(rule) { rule.analyzeFunction(function, context) }) {
        if (isSuppressed(violation.element, rule.id)) continue
        if (reportedByNestedFunction(violation.element, function, runsOnAnyFunction)) continue
        violations.add(violation.withFileSuppressFix())
      }
    }
    return violations
  }

  public fun analyzeProperty(
    property: KtProperty,
    context: AnalysisContext,
    only: ComposeRule? = null,
  ): List<ComposeRuleViolation> {
    if (!property.isCompositionLocal()) return emptyList()
    return enabledRules(context, only).flatMap { rule ->
      runRule(rule) { rule.analyzeProperty(property, context) }
        .filterNot { isSuppressed(it.element, rule.id) }
        .map { it.withFileSuppressFix() }
    }
  }

  public fun analyzeClass(
    ktClass: KtClass,
    context: AnalysisContext,
    only: ComposeRule? = null,
  ): List<ComposeRuleViolation> {
    if (!ktClass.isAnnotation()) return emptyList()
    return enabledRules(context, only).flatMap { rule ->
      if (rule !is AnnotationClassRule) return@flatMap emptyList()
      runRule(rule) { rule.analyzeClass(ktClass, context) }
        .filterNot { isSuppressed(it.element, rule.id) }
        .map { it.withFileSuppressFix() }
    }
  }

  public fun analyzeFile(
    file: KtFile,
    context: AnalysisContext,
    only: ComposeRule? = null,
  ): List<ComposeRuleViolation> {
    return enabledRules(context, only).flatMap { rule ->
      runRule(rule) { rule.analyzeElement(file, context) }
        .filterNot { isSuppressed(it.element, rule.id) }
        .map { it.withFileSuppressFix() }
    }
  }

  private fun enabledRules(context: AnalysisContext, only: ComposeRule? = null): List<ComposeRule> {
    val forced = context.config.forcedEnabledRuleIds
    val settings = ComposeGuardSettingsState.getInstance()
    return (only?.let(::listOf) ?: ComposeRuleRegistry.getAllRules())
      .filter { it.id in forced || settings.isRuleEnabled(it.id, it.enabledByDefault) }
  }

  private fun ComposeRuleViolation.withFileSuppressFix(): ComposeRuleViolation =
    copy(quickFixes = quickFixes + SuppressComposeRuleInFileFix(rule.id))

  private fun reportedByNestedFunction(
    element: PsiElement,
    function: KtNamedFunction,
    runsOnAnyFunction: Boolean,
  ): Boolean {
    val owner = PsiTreeUtil.getParentOfType(element, KtNamedFunction::class.java, false) ?: return false
    if (owner == function) return false
    return runsOnAnyFunction || owner.isComposable()
  }

  private inline fun runRule(rule: ComposeRule, block: () -> List<ComposeRuleViolation>): List<ComposeRuleViolation> {
    return try {
      block()
    } catch (e: ProcessCanceledException) {
      throw e
    } catch (e: Exception) {
      log.warn("ComposeGuard rule '${rule.id}' failed", e)
      emptyList()
    }
  }
}
