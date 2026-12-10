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
import io.androidpoet.composeguard.rules.refersTo
import org.jetbrains.kotlin.psi.KtNamedFunction

/** Removes the [fqName] annotation from the enclosing function. */
public class RemoveAnnotationFix(private val fqName: String) : LocalQuickFix {

  override fun getFamilyName(): String = "Remove annotation"

  override fun getName(): String = "Remove @${fqName.substringAfterLast('.')}"

  override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
    val function = PsiTreeUtil.getParentOfType(descriptor.psiElement, KtNamedFunction::class.java, false) ?: return
    function.annotationEntries.firstOrNull { it.typeReference?.refersTo(fqName) == true }?.delete()
  }
}
