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
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtValueArgument
import org.jetbrains.kotlin.psi.KtValueArgumentList

/** Removes the value argument the problem is reported on. */
public class RemoveArgumentFix(private val text: String) : LocalQuickFix {

  override fun getFamilyName(): String = "Remove argument"

  override fun getName(): String = text

  override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
    val argument = PsiTreeUtil.getParentOfType(descriptor.psiElement, KtValueArgument::class.java, false) ?: return
    val list = argument.parent as? KtValueArgumentList ?: return
    val call = list.parent as? KtCallExpression
    list.removeArgument(argument)
    if (list.arguments.isEmpty() && call?.lambdaArguments?.isNotEmpty() == true) list.delete()
  }
}
