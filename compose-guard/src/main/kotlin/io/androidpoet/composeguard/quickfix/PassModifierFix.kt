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

import com.intellij.codeInspection.LocalQuickFix
import com.intellij.codeInspection.ProblemDescriptor
import com.intellij.openapi.project.Project
import com.intellij.psi.util.PsiTreeUtil
import io.androidpoet.composeguard.rules.getModifierParameter
import io.androidpoet.composeguard.rules.parameterFor
import io.androidpoet.composeguard.rules.resolveTarget
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtPsiFactory

/** Passes the enclosing composable's modifier parameter to the reported call. */
public class PassModifierFix(private val modifierName: String) : LocalQuickFix {

  override fun getFamilyName(): String = "Pass modifier"

  override fun getName(): String = "Pass '$modifierName' to this call"

  override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
    val call = PsiTreeUtil.getParentOfType(descriptor.psiElement, KtCallExpression::class.java, false) ?: return
    val target = call.resolveTarget() as? KtNamedFunction ?: return
    val targetModifier = target.getModifierParameter() ?: return
    val parameterName = targetModifier.name ?: return
    val factory = KtPsiFactory(project)

    val existing = call.valueArguments.firstOrNull { call.parameterFor(it, target) == targetModifier }
    if (existing != null) {
      val current = existing.getArgumentExpression() ?: return
      val chained = current.text.removePrefix("Modifier")
      current.replace(factory.createExpression(modifierName + chained))
      return
    }
    val argument = factory.createArgument(factory.createExpression(modifierName), Name.identifier(parameterName))
    val list = call.valueArgumentList
    if (list != null) {
      list.addArgument(argument)
    } else {
      call.addAfter(factory.createCallArguments("($parameterName = $modifierName)"), call.calleeExpression)
    }
  }
}
