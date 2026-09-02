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

import com.google.gson.GsonBuilder
import io.androidpoet.composeguard.rules.ComposeRuleRegistry
import io.androidpoet.composeguard.rules.RuleSeverity
import java.io.File

public object ReportExporter {

  private val gson = GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create()

  public fun toJson(statistics: ProjectStatistics): String {
    val violations = statistics.fileStatistics.flatMap { it.violations }
    val report = linkedMapOf(
      "tool" to "ComposeGuard",
      "scannedAt" to statistics.lastScanTime,
      "scanDurationMs" to statistics.scanDurationMs,
      "totalFiles" to statistics.totalFiles,
      "filesWithViolations" to statistics.filesWithViolations,
      "totalViolations" to statistics.totalViolations,
      "bySeverity" to linkedMapOf(
        "error" to statistics.errorCount,
        "warning" to statistics.warningCount,
        "weakWarning" to statistics.weakWarningCount,
        "info" to statistics.infoCount,
      ),
      "byRule" to statistics.ruleStatistics.values.sortedByDescending { it.violationCount }.map {
        linkedMapOf("ruleId" to it.ruleId, "name" to it.ruleName, "category" to it.category.name, "count" to it.violationCount)
      },
      "violations" to violations.map {
        linkedMapOf(
          "ruleId" to it.ruleId,
          "severity" to it.severity.name,
          "message" to it.message,
          "file" to it.filePath,
          "line" to it.lineNumber,
        )
      },
    )
    return gson.toJson(report)
  }

  public fun toSarif(statistics: ProjectStatistics): String {
    val violations = statistics.fileStatistics.flatMap { it.violations }
    val usedRuleIds = violations.map { it.ruleId }.toSet()
    val rules = ComposeRuleRegistry.getAllRules().filter { it.id in usedRuleIds }.map { rule ->
      linkedMapOf(
        "id" to rule.id,
        "name" to rule.name,
        "shortDescription" to mapOf("text" to rule.description.lineSequence().first().trim()),
        "helpUri" to (rule.documentationUrl ?: "https://github.com/AndroidPoet/compose-guard"),
        "defaultConfiguration" to mapOf("level" to rule.severity.sarifLevel()),
      )
    }
    val results = violations.map {
      linkedMapOf(
        "ruleId" to it.ruleId,
        "level" to it.severity.sarifLevel(),
        "message" to mapOf("text" to it.message),
        "locations" to listOf(
          mapOf(
            "physicalLocation" to mapOf(
              "artifactLocation" to mapOf("uri" to File(it.filePath).toURI().toString()),
              "region" to mapOf("startLine" to maxOf(it.lineNumber, 1)),
            ),
          ),
        ),
      )
    }
    val sarif = linkedMapOf(
      "\$schema" to "https://json.schemastore.org/sarif-2.1.0.json",
      "version" to "2.1.0",
      "runs" to listOf(
        mapOf(
          "tool" to mapOf(
            "driver" to linkedMapOf(
              "name" to "ComposeGuard",
              "informationUri" to "https://github.com/AndroidPoet/compose-guard",
              "rules" to rules,
            ),
          ),
          "results" to results,
        ),
      ),
    )
    return gson.toJson(sarif)
  }

  private fun RuleSeverity.sarifLevel(): String = when (this) {
    RuleSeverity.ERROR -> "error"
    RuleSeverity.WARNING, RuleSeverity.WEAK_WARNING -> "warning"
    RuleSeverity.INFO -> "note"
  }
}
