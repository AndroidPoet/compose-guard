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
package io.androidpoet.composeguard.statistics

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.progress.Task
import com.intellij.openapi.project.Project
import com.intellij.openapi.roots.TestSourcesFilter
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiManager
import com.intellij.psi.search.FileTypeIndex
import com.intellij.psi.search.GlobalSearchScope
import io.androidpoet.composeguard.inspection.isEnabledInProfile
import io.androidpoet.composeguard.rules.AnalysisContext
import io.androidpoet.composeguard.rules.ComposeGuardAnalyzer
import io.androidpoet.composeguard.rules.ComposeRuleViolation
import io.androidpoet.composeguard.rules.RuleCategory
import io.androidpoet.composeguard.rules.RuleSeverity
import io.androidpoet.composeguard.settings.ComposeGuardSettingsState
import org.jetbrains.kotlin.idea.KotlinFileType
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtTreeVisitorVoid
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

@Service(Service.Level.PROJECT)
public class ComposeGuardStatisticsService(private val project: Project) {

  private val log = logger<ComposeGuardStatisticsService>()

  @Volatile
  private var currentStatistics: ProjectStatistics = ProjectStatistics.empty()
  private val listeners = CopyOnWriteArrayList<StatisticsListener>()
  private val scanning = AtomicBoolean(false)

  public fun interface StatisticsListener {
    public fun onStatisticsUpdated(statistics: ProjectStatistics)
  }

  public fun addListener(listener: StatisticsListener) {
    listeners.add(listener)
  }

  public fun removeListener(listener: StatisticsListener) {
    listeners.remove(listener)
  }

  public fun getCurrentStatistics(): ProjectStatistics = currentStatistics

  public fun isScanning(): Boolean = scanning.get()

  public fun scanProject(onComplete: (() -> Unit)? = null) {
    if (!scanning.compareAndSet(false, true)) return

    notifyListeners(currentStatistics.copy())

    ProgressManager.getInstance().run(object : Task.Backgroundable(project, "Scanning Compose Files", true) {
      override fun run(indicator: ProgressIndicator) {
        indicator.isIndeterminate = false
        indicator.text = "Collecting Kotlin files..."

        val startTime = System.currentTimeMillis()
        val violations = mutableListOf<ViolationInfo>()
        val filesAnalyzed = mutableSetOf<String>()

        try {
          val kotlinFiles = ReadAction.compute<Collection<VirtualFile>, Throwable> {
            FileTypeIndex.getFiles(KotlinFileType.INSTANCE, GlobalSearchScope.projectScope(project))
          }

          val totalFiles = kotlinFiles.size
          val analyzeTestSources = ComposeGuardSettingsState.getInstance().analyzeTestSources
          var processedFiles = 0

          for (virtualFile in kotlinFiles) {
            if (indicator.isCanceled) break

            indicator.fraction = processedFiles.toDouble() / totalFiles
            indicator.text2 = "Analyzing: ${virtualFile.name}"

            ReadAction.run<Throwable> {
              if (!analyzeTestSources && TestSourcesFilter.isTestSources(virtualFile, project)) return@run
              val psiFile = PsiManager.getInstance(project).findFile(virtualFile)
              if (psiFile is KtFile) {
                val fileViolations = analyzeFile(psiFile)
                if (fileViolations.isNotEmpty()) {
                  violations.addAll(fileViolations)
                  filesAnalyzed.add(virtualFile.path)
                }
              }
            }

            processedFiles++
          }

          val scanDuration = System.currentTimeMillis() - startTime
          currentStatistics =
            buildStatistics(violations, filesAnalyzed.size, totalFiles, scanDuration)
        } catch (e: ProcessCanceledException) {
          throw e
        } catch (e: Exception) {
          log.warn("ComposeGuard project scan failed", e)
          currentStatistics = ProjectStatistics.empty()
        } finally {
          scanning.set(false)
        }
      }

      override fun onSuccess() {
        notifyListeners(currentStatistics)
        onComplete?.invoke()
      }

      override fun onCancel() {
        scanning.set(false)
        notifyListeners(currentStatistics)
      }
    })
  }

  private fun analyzeFile(file: KtFile): List<ViolationInfo> {
    val violations = mutableListOf<ViolationInfo>()
    val context = AnalysisContext(file, isOnTheFly = false)

    fun record(violation: ComposeRuleViolation) {
      if (violation.isEnabledInProfile()) violations.add(createViolationInfo(violation, file))
    }

    file.accept(object : KtTreeVisitorVoid() {
      override fun visitKtFile(file: KtFile) {
        super.visitKtFile(file)
        ComposeGuardAnalyzer.analyzeFile(file, context).forEach(::record)
      }

      override fun visitNamedFunction(function: KtNamedFunction) {
        super.visitNamedFunction(function)
        ComposeGuardAnalyzer.analyzeFunction(function, context).forEach(::record)
      }

      override fun visitProperty(property: KtProperty) {
        super.visitProperty(property)
        ComposeGuardAnalyzer.analyzeProperty(property, context).forEach(::record)
      }

      override fun visitClass(klass: KtClass) {
        super.visitClass(klass)
        ComposeGuardAnalyzer.analyzeClass(klass, context).forEach(::record)
      }
    })

    return violations
  }

  private fun createViolationInfo(violation: ComposeRuleViolation, file: KtFile): ViolationInfo {
    val document = file.viewProvider.document
    val lineNumber = document?.getLineNumber(violation.element.textOffset)?.plus(1) ?: 0

    return ViolationInfo(
      ruleId = violation.rule.id,
      ruleName = violation.rule.name,
      category = violation.rule.category,
      severity = violation.rule.severity,
      message = violation.message,
      filePath = file.virtualFile?.path ?: "",
      fileName = file.name,
      lineNumber = lineNumber,
    )
  }

  private fun buildStatistics(
    violations: List<ViolationInfo>,
    filesWithViolations: Int,
    totalFiles: Int,
    scanDurationMs: Long,
  ): ProjectStatistics {
    val byCategory = violations.groupBy { it.category }
    val categoryStats = RuleCategory.entries.associateWith { category ->
      val categoryViolations = byCategory[category] ?: emptyList()
      val byRule = categoryViolations.groupBy { it.ruleId }

      CategoryStatistics(
        category = category,
        totalViolations = categoryViolations.size,
        ruleStatistics = byRule.map { (ruleId, ruleViolations) ->
          val first = ruleViolations.first()
          RuleStatistics(
            ruleId = ruleId,
            ruleName = first.ruleName,
            category = first.category,
            severity = first.severity,
            violationCount = ruleViolations.size,
            violations = ruleViolations,
          )
        }.sortedByDescending { it.violationCount },
        errorCount = categoryViolations.count { it.severity == RuleSeverity.ERROR },
        warningCount = categoryViolations.count { it.severity == RuleSeverity.WARNING },
        weakWarningCount = categoryViolations.count { it.severity == RuleSeverity.WEAK_WARNING },
        infoCount = categoryViolations.count { it.severity == RuleSeverity.INFO },
      )
    }

    val byFile = violations.groupBy { it.filePath }
    val fileStats = byFile.map { (filePath, fileViolations) ->
      FileStatistics(
        filePath = filePath,
        fileName = fileViolations.first().fileName,
        totalViolations = fileViolations.size,
        violations = fileViolations,
        errorCount = fileViolations.count { it.severity == RuleSeverity.ERROR },
        warningCount = fileViolations.count { it.severity == RuleSeverity.WARNING },
      )
    }.sortedByDescending { it.totalViolations }

    val byRule = violations.groupBy { it.ruleId }
    val ruleStats = byRule.mapValues { (ruleId, ruleViolations) ->
      val first = ruleViolations.first()
      RuleStatistics(
        ruleId = ruleId,
        ruleName = first.ruleName,
        category = first.category,
        severity = first.severity,
        violationCount = ruleViolations.size,
        violations = ruleViolations,
      )
    }

    return ProjectStatistics(
      totalFiles = totalFiles,
      filesWithViolations = filesWithViolations,
      totalViolations = violations.size,
      categoryStatistics = categoryStats,
      fileStatistics = fileStats,
      ruleStatistics = ruleStats,
      errorCount = violations.count { it.severity == RuleSeverity.ERROR },
      warningCount = violations.count { it.severity == RuleSeverity.WARNING },
      weakWarningCount = violations.count { it.severity == RuleSeverity.WEAK_WARNING },
      infoCount = violations.count { it.severity == RuleSeverity.INFO },
      scanDurationMs = scanDurationMs,
      lastScanTime = System.currentTimeMillis(),
    )
  }

  private fun notifyListeners(statistics: ProjectStatistics) {
    ApplicationManager.getApplication().invokeLater {
      for (listener in listeners) {
        listener.onStatisticsUpdated(statistics)
      }
    }
  }

  public companion object {
    public fun getInstance(project: Project): ComposeGuardStatisticsService {
      return project.service()
    }
  }
}
