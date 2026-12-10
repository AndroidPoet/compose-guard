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

import com.intellij.codeHighlighting.HighlightDisplayLevel
import com.intellij.codeInsight.daemon.HighlightDisplayKey
import com.intellij.codeInspection.LocalInspectionEP
import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.ex.LocalInspectionToolWrapper
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.profile.codeInspection.InspectionProjectProfileManager
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import io.androidpoet.composeguard.rules.ComposeGuardAnalyzer
import io.androidpoet.composeguard.rules.ComposeRuleRegistry
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNamedFunction

/** The tools exactly as plugin.xml registers them: one [ComposeGuardInspection] per rule. */
internal fun registeredComposeGuardInspections(): List<LocalInspectionTool> {
  return LocalInspectionEP.LOCAL_INSPECTION.extensionList
    .filter { it.implementationClass == ComposeGuardInspection::class.java.name }
    .map { LocalInspectionToolWrapper(it).tool }
}

class PerRuleInspectionTest : BasePlatformTestCase() {

  private val code = """
    annotation class Composable

    @Composable fun Counter(count: State<Int>, items: MutableList<Int>) { }
  """.trimIndent()

  private fun tool(ruleId: String): LocalInspectionTool =
    registeredComposeGuardInspections().first { it.shortName == "ComposeGuard$ruleId" }

  private fun reports(): List<String> {
    myFixture.configureByText("Sample.kt", code)
    // Compiler diagnostics are bracketed too (`[UNUSED_PARAMETER]`): keep only ComposeGuard's.
    val ruleIds = ComposeRuleRegistry.getAllRules().map { "[${it.id}]" }
    return myFixture.doHighlighting().mapNotNull { it.description }.filter { report -> ruleIds.any(report::startsWith) }
  }

  fun test_everyRuleIsRegisteredUnderItsOwnShortName() {
    val shortNames = registeredComposeGuardInspections().map { it.shortName }

    assertEquals(shortNames.size, shortNames.toSet().size)
    assertTrue(shortNames.containsAll(listOf("ComposeGuardStateParameter", "ComposeGuardMutableParameter")))
  }

  fun test_enabledInspection_reportsOnlyItsOwnRule() {
    myFixture.enableInspections(tool("StateParameter"))

    val reports = reports()

    assertEquals(1, reports.size)
    assertTrue(reports.single(), reports.single().startsWith("[StateParameter]"))
  }

  fun test_twoInspections_reportIndependently() {
    myFixture.enableInspections(tool("StateParameter"), tool("MutableParameter"))

    val rules = reports().map { it.substringBefore(']') + "]" }.toSet()

    assertEquals(setOf("[StateParameter]", "[MutableParameter]"), rules)
  }

  fun test_severityComesFromTheInspectionProfile() {
    val tool = tool("StateParameter")
    myFixture.enableInspections(tool)
    val profile = InspectionProjectProfileManager.getInstance(project).currentProfile
    profile.setErrorLevel(HighlightDisplayKey.find(tool.shortName)!!, HighlightDisplayLevel.ERROR, project)
    myFixture.configureByText("Sample.kt", code)

    val severity = myFixture.doHighlighting().single { it.description?.startsWith("[StateParameter]") == true }.severity

    assertEquals(HighlightSeverity.ERROR, severity)
  }

  fun test_isEnabledInProfile_falseOnceTheInspectionIsDisabled() {
    val tool = tool("StateParameter")
    myFixture.enableInspections(tool)
    val file = myFixture.configureByText("Sample.kt", code) as KtFile
    val function = PsiTreeUtil.findChildOfType(file, KtNamedFunction::class.java)!!
    val violation = ComposeGuardAnalyzer.functionViolations(function).first { it.rule.id == "StateParameter" }
    val enabledBefore = violation.isEnabledInProfile()

    myFixture.disableInspections(tool)

    assertTrue(enabledBefore)
    assertFalse(violation.isEnabledInProfile())
  }

  fun test_description_namesTheRuleAndItsSuppressId() {
    val description = tool("StateParameter").staticDescription.orEmpty()

    assertTrue(description, description.contains("@Suppress(\"StateParameter\")"))
  }
}
