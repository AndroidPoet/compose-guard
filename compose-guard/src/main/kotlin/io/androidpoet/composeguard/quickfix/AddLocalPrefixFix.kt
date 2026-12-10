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
import com.intellij.psi.search.searches.ReferencesSearch
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtPsiFactory

public class AddLocalPrefixFix(
  private val currentName: String,
) : LocalQuickFix, HighPriorityAction {

  override fun getFamilyName(): String = "Add Local prefix"

  private val newName: String = "Local" + currentName.replaceFirstChar { it.uppercase() }

  override fun getName(): String = "Rename to '$newName'"

  override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
    val property = descriptor.psiElement as? KtProperty
      ?: descriptor.psiElement.parent as? KtProperty
      ?: return

    val nameIdentifier = property.nameIdentifier ?: return

    // Rename references too, not just the declaration — otherwise every read of the
    // CompositionLocal would dangle. Search before renaming the declaration; resolution-based
    // search only touches genuine references to this property.
    val references = ReferencesSearch.search(property).findAll()
    for (reference in references) {
      reference.handleElementRename(newName)
    }

    val factory = KtPsiFactory(project)
    val newIdentifier = factory.createIdentifier(newName)
    nameIdentifier.replace(newIdentifier)
  }
}
