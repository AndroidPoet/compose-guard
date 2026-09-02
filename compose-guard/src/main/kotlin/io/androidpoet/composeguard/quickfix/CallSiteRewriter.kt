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

import com.intellij.psi.search.searches.ReferencesSearch
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtPsiFactory

internal object CallSiteRewriter {

  fun nameArgumentsAtCallSites(function: KtNamedFunction, factory: KtPsiFactory) {
    val params = function.valueParameters
    if (params.any { it.isVarArg }) return
    val paramNames = params.map { it.name ?: return }
    val calls = ReferencesSearch.search(function).findAll().mapNotNull { reference ->
      val callee = reference.element
      (callee.parent as? KtCallExpression)?.takeIf { it.calleeExpression == callee }
    }.distinct()
    for (call in calls) {
      rewriteCall(call, paramNames, factory)
    }
  }

  private fun rewriteCall(call: KtCallExpression, paramNames: List<String>, factory: KtPsiFactory) {
    val arguments = call.valueArguments
    if (arguments.none { !it.isNamed() }) return
    val namedParams = arguments.mapNotNull { it.getArgumentName()?.asName?.asString() }.toSet()
    val positionalTargets = paramNames.filter { it !in namedParams }.iterator()
    val renderedArguments = mutableListOf<String>()
    for (argument in arguments) {
      val expressionText = argument.getArgumentExpression()?.text ?: return
      val name = argument.getArgumentName()?.asName?.asString()
        ?: (if (positionalTargets.hasNext()) positionalTargets.next() else return)
      renderedArguments.add("$name = $expressionText")
    }
    val typeArguments = call.typeArgumentList?.text.orEmpty()
    val calleeText = call.calleeExpression?.text ?: return
    val newCall = factory.createExpression("$calleeText$typeArguments(${renderedArguments.joinToString(", ")})")
    call.replace(newCall)
  }
}
