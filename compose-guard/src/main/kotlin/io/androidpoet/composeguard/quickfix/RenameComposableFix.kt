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
import org.jetbrains.kotlin.psi.KtNamedDeclaration
import org.jetbrains.kotlin.psi.KtPsiFactory

public class RenameComposableFix(
  private val suggestedName: String,
) : LocalQuickFix, HighPriorityAction {

  override fun getFamilyName(): String = "Rename composable"

  override fun getName(): String = "Rename to '$suggestedName'"

  override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
    val element = descriptor.psiElement
    val declaration = when (element) {
      is KtNamedDeclaration -> element
      else -> element.parent as? KtNamedDeclaration
    } ?: return

    val nameIdentifier = declaration.nameIdentifier ?: return

    // Find call sites BEFORE renaming the declaration — once the declaration is renamed the old
    // name no longer resolves to it and the search returns nothing. Resolution-based search only
    // matches genuine references to THIS composable, so unrelated same-named symbols (e.g. the
    // LazyListScope.item { } DSL when renaming a composable called `item`) are left untouched.
    val references = ReferencesSearch.search(declaration).findAll()

    for (reference in references) {
      reference.handleElementRename(suggestedName)
    }

    val factory = KtPsiFactory(project)
    val newIdentifier = factory.createIdentifier(suggestedName)
    nameIdentifier.replace(newIdentifier)
  }

  public companion object {
    public fun toPascalCase(name: String): String {
      if (name.isEmpty()) return name
      return name.replaceFirstChar { it.uppercase() }
    }

    public fun toCamelCase(name: String): String {
      if (name.isEmpty()) return name
      return name.replaceFirstChar { it.lowercase() }
    }
  }
}
