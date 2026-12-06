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
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtPsiFactory
import org.jetbrains.kotlin.resolve.ImportPath

/** Annotates the enclosing function with [fqName], importing it when needed. */
public class AddAnnotationFix(private val fqName: String) : LocalQuickFix {

  private val shortName = fqName.substringAfterLast('.')

  override fun getFamilyName(): String = "Add annotation"

  override fun getName(): String = "Add @$shortName"

  override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
    val function = PsiTreeUtil.getParentOfType(descriptor.psiElement, KtNamedFunction::class.java, false) ?: return
    val file = function.containingKtFile
    val factory = KtPsiFactory(project)
    function.addAnnotationEntry(factory.createAnnotationEntry("@$shortName"))
    val imported = file.importDirectives.any { directive ->
      val path = directive.importedFqName?.asString()
      path == fqName || (directive.isAllUnder && path == fqName.substringBeforeLast('.'))
    }
    if (!imported) file.importList?.add(factory.createImportDirective(ImportPath(FqName(fqName), false)))
  }
}
