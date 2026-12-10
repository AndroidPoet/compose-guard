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
package io.androidpoet.composeguard.config

public object EditorConfigParser {

  public data class Result(val isRoot: Boolean, val properties: Map<String, String>)

  public fun parse(text: String): Result {
    var isRoot = false
    var inSection = false
    var sectionApplies = false
    val properties = LinkedHashMap<String, String>()

    for (rawLine in text.lineSequence()) {
      val line = rawLine.trim()
      if (line.isEmpty() || line.startsWith("#") || line.startsWith(";")) continue

      if (line.startsWith("[") && line.endsWith("]")) {
        inSection = true
        sectionApplies = sectionAppliesToKotlin(line.substring(1, line.length - 1))
        continue
      }

      val separator = line.indexOfAny(charArrayOf('=', ':'))
      if (separator < 0) continue
      val key = line.substring(0, separator).trim().lowercase()
      val value = line.substring(separator + 1).trim()

      if (!inSection && key == "root") {
        isRoot = value.equals("true", ignoreCase = true)
        continue
      }
      if (inSection && sectionApplies && key.startsWith("compose_")) {
        properties[key] = value
      }
    }

    return Result(isRoot, properties)
  }

  private fun sectionAppliesToKotlin(pattern: String): Boolean {
    val tokens = pattern.split(',', '{', '}', '/', '*', '.', ' ').filter { it.isNotEmpty() }
    return tokens.isEmpty() || "kt" in tokens || "kts" in tokens
  }
}
