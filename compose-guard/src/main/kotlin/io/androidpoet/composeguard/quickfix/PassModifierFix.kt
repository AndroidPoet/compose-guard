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
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtPsiFactory

/**
 * Passes the enclosing composable's modifier parameter to the reported call. Everything it needs is
 * worked out when the problem is found, because references must not be resolved while writing.
 *
 * @param parameterName the callee's modifier parameter.
 * @param argumentIndex the argument already bound to that parameter (a fresh `Modifier…`), if any.
 */
public class PassModifierFix(
  private val modifierName: String,
  private val parameterName: String,
  private val argumentIndex: Int?,
) : LocalQuickFix {

  override fun getFamilyName(): String = "Pass modifier"

  override fun getName(): String = "Pass '$modifierName' to this call"

  override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
    val call = PsiTreeUtil.getParentOfType(descriptor.psiElement, KtCallExpression::class.java, false) ?: return
    val factory = KtPsiFactory(project)

    if (argumentIndex != null) {
      val current = call.valueArguments.getOrNull(argumentIndex)?.getArgumentExpression() ?: return
      current.replace(factory.createExpression(modifierName + current.text.removePrefix("Modifier")))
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
