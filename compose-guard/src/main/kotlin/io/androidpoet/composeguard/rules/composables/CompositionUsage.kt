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
package io.androidpoet.composeguard.rules.composables

import com.intellij.psi.util.PsiTreeUtil
import io.androidpoet.composeguard.rules.hasComposableGetter
import io.androidpoet.composeguard.rules.isComposableWhenCalled
import io.androidpoet.composeguard.rules.isReadOnlyComposableDeclaration
import io.androidpoet.composeguard.rules.resolveTarget
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtLabelReferenceExpression
import org.jetbrains.kotlin.psi.KtOperationReferenceExpression
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtSimpleNameExpression
import org.jetbrains.kotlin.psi.KtTypeReference
import org.jetbrains.kotlin.psi.KtValueArgumentName

/** How an expression takes part in composition, as far as resolution can tell. */
internal enum class CompositionUse { NONE, READ_ONLY, FULL, UNKNOWN }

internal fun KtCallExpression.compositionUse(): CompositionUse {
  val target = resolveTarget() ?: return CompositionUse.UNKNOWN
  return when (target.isComposableWhenCalled()) {
    null -> CompositionUse.UNKNOWN
    false -> CompositionUse.NONE
    true -> if (target.isReadOnlyComposableDeclaration()) CompositionUse.READ_ONLY else CompositionUse.FULL
  }
}

/** For a name read as a value (see [isValueRead]): composable getters and `Local….current`. */
internal fun KtSimpleNameExpression.compositionUse(): CompositionUse {
  if (isCompositionLocalCurrent()) return CompositionUse.READ_ONLY
  val property = (resolveTarget() ?: return CompositionUse.UNKNOWN) as? KtProperty ?: return CompositionUse.NONE
  if (!property.hasComposableGetter()) return CompositionUse.NONE
  return if (property.isReadOnlyComposableDeclaration()) CompositionUse.READ_ONLY else CompositionUse.FULL
}

/** A name that stands for a value being read, rather than a callee, operator, label, type or argument name. */
internal fun KtSimpleNameExpression.isValueRead(): Boolean {
  if ((parent as? KtCallExpression)?.calleeExpression == this) return false
  if (this is KtOperationReferenceExpression || this is KtLabelReferenceExpression) return false
  if (parent is KtValueArgumentName) return false
  return PsiTreeUtil.getParentOfType(this, KtTypeReference::class.java) == null
}

private fun KtSimpleNameExpression.isCompositionLocalCurrent(): Boolean {
  if (getReferencedName() != "current") return false
  val qualified = parent as? KtDotQualifiedExpression ?: return false
  if (qualified.selectorExpression != this) return false
  val receiver = qualified.receiverExpression
  val receiverName = (receiver as? KtDotQualifiedExpression)?.selectorExpression?.text ?: receiver.text
  return receiverName.startsWith("Local")
}
