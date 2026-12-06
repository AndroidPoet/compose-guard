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

import io.androidpoet.composeguard.rules.ComposeRuleRegistry
import io.androidpoet.composeguard.rules.RuleSeverity
import org.w3c.dom.Node
import org.xml.sax.InputSource
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals

class InspectionRegistrationTest {

  private data class Registration(val shortName: String, val displayName: String, val group: String, val level: String)

  @Test
  fun test_pluginXml_registersOneInspectionPerRule() {
    val expected = ComposeRuleRegistry.getAllRules().map { rule ->
      Registration(
        shortName = ComposeGuardInspection.shortNameFor(rule),
        displayName = rule.name,
        group = rule.category.displayName,
        level = when (rule.severity) {
          RuleSeverity.ERROR -> "ERROR"
          RuleSeverity.WARNING -> "WARNING"
          RuleSeverity.WEAK_WARNING -> "WEAK WARNING"
          RuleSeverity.INFO -> "INFORMATION"
        },
      )
    }

    val registered = inspectionNodes().map { node ->
      Registration(node.attribute("shortName"), node.attribute("displayName"), node.attribute("groupName"), node.attribute("level"))
    }

    assertEquals(expected, registered)
  }

  @Test
  fun test_pluginXml_everyInspectionIsEnabledSoComposeGuardSettingsDecide() {
    val enabledFlags = inspectionNodes().map { it.attribute("enabledByDefault") }.distinct()

    assertEquals(listOf("true"), enabledFlags)
  }

  private fun inspectionNodes(): List<Node> {
    val implClass = ComposeGuardInspection::class.java.name
    val stream = javaClass.classLoader.getResourceAsStream("META-INF/plugin.xml")!!
    val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(InputSource(stream))
    val nodes = document.getElementsByTagName("localInspection")
    return (0 until nodes.length).map { nodes.item(it) }.filter { it.attribute("implementationClass") == implClass }
  }
}

private fun Node.attribute(name: String): String {
  return attributes.getNamedItem(name)?.nodeValue
    ?: error("Missing attribute '$name' on localInspection node")
}
