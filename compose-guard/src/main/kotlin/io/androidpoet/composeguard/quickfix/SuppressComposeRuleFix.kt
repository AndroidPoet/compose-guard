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

import com.intellij.codeInsight.intention.LowPriorityAction
import com.intellij.codeInspection.LocalQuickFix
import com.intellij.codeInspection.ProblemDescriptor
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiElement
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtDeclaration
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtPsiFactory

public class SuppressComposeRuleFix(
  private val ruleId: String,
) : LocalQuickFix, LowPriorityAction {

  override fun getFamilyName(): String = "Suppress compose rule"

  override fun getName(): String = "Suppress '$ruleId'"

  override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
    val psiElement = descriptor.psiElement ?: return
    val element = findAnnotatableElement(psiElement) ?: return

    val existingSuppress = element.annotationEntries.find {
      it.shortName?.asString() == "Suppress"
    }

    val factory = KtPsiFactory(project)

    if (existingSuppress != null) {
      addToExistingSuppress(factory, existingSuppress)
    } else {
      addNewSuppressAnnotation(factory, element)
    }
  }

  private fun findAnnotatableElement(element: PsiElement): KtDeclaration? {
    var current: PsiElement? = element
    while (current != null) {
      when (current) {
        is KtNamedFunction -> return current
        is KtProperty -> return current
        is KtClassOrObject -> return current
      }
      current = current.parent
    }
    return null
  }

  private fun addNewSuppressAnnotation(factory: KtPsiFactory, element: KtDeclaration) {
    val modifierList = element.modifierList
    if (modifierList != null) {
      val annotation = factory.createAnnotationEntry("@Suppress(\"$ruleId\")")
      modifierList.addBefore(annotation, modifierList.firstChild)
      return
    }
    val newModifierList = factory.createModifierList("@Suppress(\"$ruleId\")")
    val anchor = when (element) {
      is KtNamedFunction -> element.funKeyword
      is KtProperty -> element.valOrVarKeyword
      is KtClassOrObject -> element.getDeclarationKeyword()
      else -> null
    } ?: element.firstChild
    element.addBefore(newModifierList, anchor)
  }

  private fun addToExistingSuppress(
    factory: KtPsiFactory,
    suppress: org.jetbrains.kotlin.psi.KtAnnotationEntry,
  ) {
    val valueArguments = suppress.valueArgumentList?.arguments ?: emptyList()
    val alreadyExists = valueArguments.any { arg ->
      val text = arg.getArgumentExpression()?.text?.trim('"') ?: ""
      text == ruleId
    }

    if (alreadyExists) return

    val existingArgs = valueArguments.joinToString(", ") {
      it.getArgumentExpression()?.text ?: ""
    }

    val newArgs = if (existingArgs.isEmpty()) {
      "\"$ruleId\""
    } else {
      "$existingArgs, \"$ruleId\""
    }

    val newAnnotation = factory.createAnnotationEntry("@Suppress($newArgs)")
    suppress.replace(newAnnotation)
  }
}
