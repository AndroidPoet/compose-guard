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
package io.androidpoet.composeguard.quickfix

import com.intellij.codeInsight.intention.HighPriorityAction
import com.intellij.codeInspection.LocalQuickFix
import com.intellij.codeInspection.ProblemDescriptor
import com.intellij.openapi.project.Project
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtPsiFactory
import org.jetbrains.kotlin.resolve.ImportPath

public class UseLambdaModifierFix(
  private val modifierName: String,
  private val lambdaVersion: String,
) : LocalQuickFix, HighPriorityAction {

  override fun getFamilyName(): String = "Use lambda-based modifier"

  override fun getName(): String = "Convert to $lambdaVersion"

  override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
    val element = descriptor.psiElement
    val callExpr = element as? KtCallExpression
      ?: element.parent as? KtCallExpression
      ?: return

    val factory = KtPsiFactory(project)
    val file = callExpr.containingKtFile
    val args = callExpr.valueArguments

    when (modifierName) {
      "offset" -> {
        convertOffset(factory, callExpr, args)
        addImportsIfNeeded(project, file, listOf("androidx.compose.foundation.layout.offset", "androidx.compose.ui.unit.IntOffset"))
      }
      "alpha" -> {
        convertAlpha(factory, callExpr, args)
        addImportsIfNeeded(project, file, listOf("androidx.compose.ui.graphics.graphicsLayer"))
      }
      "rotate" -> {
        convertRotate(factory, callExpr, args)
        addImportsIfNeeded(project, file, listOf("androidx.compose.ui.graphics.graphicsLayer"))
      }
      "scale" -> {
        convertScale(factory, callExpr, args)
        addImportsIfNeeded(project, file, listOf("androidx.compose.ui.graphics.graphicsLayer"))
      }
      else -> return
    }
  }

  private fun convertOffset(factory: KtPsiFactory, callExpr: KtCallExpression, args: List<org.jetbrains.kotlin.psi.KtValueArgument>) {
    val xArg = args.find { it.getArgumentName()?.asName?.asString() == "x" }?.getArgumentExpression()?.text
      ?: args.getOrNull(0)?.getArgumentExpression()?.text
      ?: "0"
    val yArg = args.find { it.getArgumentName()?.asName?.asString() == "y" }?.getArgumentExpression()?.text
      ?: args.getOrNull(1)?.getArgumentExpression()?.text
      ?: "0"

    val xPixels = convertDpToPixels(xArg)
    val yPixels = convertDpToPixels(yArg)

    val newCallText = "offset { IntOffset($xPixels, $yPixels) }"
    val newCall = factory.createExpression(newCallText)
    callExpr.replace(newCall)
  }

  private fun convertAlpha(factory: KtPsiFactory, callExpr: KtCallExpression, args: List<org.jetbrains.kotlin.psi.KtValueArgument>) {
    val alphaValue = args.firstOrNull()?.getArgumentExpression()?.text ?: "1f"
    val newCallText = "graphicsLayer { alpha = $alphaValue }"
    val newCall = factory.createExpression(newCallText)
    callExpr.replace(newCall)
  }

  private fun convertRotate(factory: KtPsiFactory, callExpr: KtCallExpression, args: List<org.jetbrains.kotlin.psi.KtValueArgument>) {
    val degrees = args.firstOrNull()?.getArgumentExpression()?.text ?: "0f"
    val newCallText = "graphicsLayer { rotationZ = $degrees }"
    val newCall = factory.createExpression(newCallText)
    callExpr.replace(newCall)
  }

  private fun convertScale(factory: KtPsiFactory, callExpr: KtCallExpression, args: List<org.jetbrains.kotlin.psi.KtValueArgument>) {
    val scaleX = args.find { it.getArgumentName()?.asName?.asString() == "scaleX" }?.getArgumentExpression()?.text
    val scaleY = args.find { it.getArgumentName()?.asName?.asString() == "scaleY" }?.getArgumentExpression()?.text
    val uniformScale = args.firstOrNull()?.getArgumentExpression()?.text

    val newCallText = if (scaleX != null || scaleY != null) {
      "graphicsLayer { scaleX = ${scaleX ?: "1f"}; scaleY = ${scaleY ?: "1f"} }"
    } else {
      val scale = uniformScale ?: "1f"
      "graphicsLayer { scaleX = $scale; scaleY = $scale }"
    }

    val newCall = factory.createExpression(newCallText)
    callExpr.replace(newCall)
  }

  private fun convertDpToPixels(dpValue: String): String {
    val trimmed = dpValue.trim()
    if (trimmed.matches(Regex("-?\\d+"))) return trimmed
    return "($trimmed).roundToPx()"
  }

  private fun addImportsIfNeeded(project: Project, file: KtFile, fqNames: List<String>) {
    val factory = KtPsiFactory(project)
    for (fqNameStr in fqNames) {
      if (file.importDirectives.any { it.importedFqName?.asString() == fqNameStr }) continue
      val importPath = ImportPath(FqName(fqNameStr), false)
      file.importList?.add(factory.createImportDirective(importPath))
    }
  }
}
