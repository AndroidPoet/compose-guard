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
package io.androidpoet.composeguard.rules

import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import io.androidpoet.composeguard.config.ComposeGuardConfig
import org.jetbrains.kotlin.idea.references.mainReference
import org.jetbrains.kotlin.psi.KtAnnotationEntry
import org.jetbrains.kotlin.psi.KtBlockExpression
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtContainerNodeForControlStructureBody
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtFunctionLiteral
import org.jetbrains.kotlin.psi.KtIfExpression
import org.jetbrains.kotlin.psi.KtLambdaArgument
import org.jetbrains.kotlin.psi.KtLambdaExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtParenthesizedExpression
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtQualifiedExpression
import org.jetbrains.kotlin.psi.KtUserType
import org.jetbrains.kotlin.psi.KtValueArgument
import org.jetbrains.kotlin.psi.KtWhenEntry
import org.jetbrains.kotlin.psi.KtWhenExpression

private const val COMPOSABLE_ANNOTATION = "Composable"
private const val PREVIEW_ANNOTATION = "Preview"

private val nonPreviewAnnotations = setOf(
  "Composable",
  "Suppress",
  "Deprecated",
  "OptIn",
  "Stable",
  "Immutable",
  "NonRestartableComposable",
  "NonSkippableComposable",
  "ReadOnlyComposable",
  "ExplicitGroupsComposable",
  "JvmStatic",
  "JvmName",
  "JvmOverloads",
  "Throws",
  "Inject",
  "Named",
  "Test",
  "ExperimentalMaterial3Api",
  "ExperimentalFoundationApi",
  "ExperimentalComposeUiApi",
  "ExperimentalAnimationApi",
)

internal val transparentComposableWrappers = setOf(
  "CompositionLocalProvider",
  "key",
)

/**
 * PascalCase composables that register behavior or run effects but emit no UI. Shared so every rule
 * that distinguishes real content emission from these (e.g. ContentEmission, MultipleContentEmitters,
 * ModifierRequired) stays in sync — add a new non-emitting composable here once.
 */
internal val nonEmittingEffectComposables = setOf(
  "LaunchedEffect",
  "DisposableEffect",
  "SideEffect",
  "BackHandler",
  "PredictiveBackHandler",
  "LifecycleStartEffect",
  "LifecycleResumeEffect",
  "LifecycleEventEffect",
  "ReportDrawn",
  "ReportDrawnWhen",
  "ReportDrawnAfter",
)

private val scopeFunctions = setOf(
  "run",
  "let",
  "apply",
  "also",
  "with",
  "lazy",
  "produceState",
)

private val sideEffectComposables = nonEmittingEffectComposables + setOf(
  "remember",
  "rememberSaveable",
  "derivedStateOf",
)

internal fun KtNamedFunction.isComposable(): Boolean {
  return annotationEntries.any {
    it.shortName?.asString() == COMPOSABLE_ANNOTATION
  }
}

internal fun KtNamedFunction.isPreview(): Boolean {
  return annotationEntries.any { annotation ->
    val shortName = annotation.shortName?.asString() ?: return@any false
    if (shortName == PREVIEW_ANNOTATION) {
      return@any true
    }
    if (shortName in nonPreviewAnnotations) {
      return@any false
    }

    try {
      val typeReference = annotation.typeReference
      val userType = typeReference?.typeElement as? KtUserType
      val referenceExpression = userType?.referenceExpression
      val annotationClass = referenceExpression?.mainReference?.resolve() as? KtClass

      annotationClass?.annotationEntries?.any {
        it.shortName?.asString() == PREVIEW_ANNOTATION
      } == true
    } catch (e: Exception) {
      false
    }
  }
}

internal fun KtNamedFunction.isPublic(): Boolean {
  return !hasModifier(org.jetbrains.kotlin.lexer.KtTokens.PRIVATE_KEYWORD) &&
    !hasModifier(org.jetbrains.kotlin.lexer.KtTokens.INTERNAL_KEYWORD) &&
    !hasModifier(org.jetbrains.kotlin.lexer.KtTokens.PROTECTED_KEYWORD)
}

internal fun KtNamedFunction.isInternal(): Boolean {
  return hasModifier(org.jetbrains.kotlin.lexer.KtTokens.INTERNAL_KEYWORD)
}

internal fun KtNamedFunction.isPrivate(): Boolean {
  return hasModifier(org.jetbrains.kotlin.lexer.KtTokens.PRIVATE_KEYWORD)
}

internal fun KtNamedFunction.returnsUnit(): Boolean {
  val returnType = typeReference?.text
  if (returnType != null) return returnType == "Unit" || returnType == "kotlin.Unit"
  if (hasBlockBody()) return true
  return bodyExpression?.isUnitLikeExpression() == true
}

private fun KtExpression.isUnitLikeExpression(): Boolean {
  return when (this) {
    is KtCallExpression -> calleeExpression?.text?.firstOrNull()?.isUpperCase() == true
    is KtQualifiedExpression -> selectorExpression?.isUnitLikeExpression() == true
    is KtParenthesizedExpression -> expression?.isUnitLikeExpression() == true
    is KtIfExpression, is KtWhenExpression -> true
    else -> false
  }
}

internal fun KtParameter.isModifierType(config: ComposeGuardConfig = ComposeGuardConfig.EMPTY): Boolean {
  val typeName = typeReference?.text ?: return false
  return typeName == "Modifier" || typeName.endsWith(".Modifier") || typeName in config.customModifiers
}

internal fun KtNamedFunction.getModifierParameter(config: ComposeGuardConfig = ComposeGuardConfig.EMPTY): KtParameter? {
  val modifierParams = valueParameters.filter { it.isModifierType(config) }
  return modifierParams.firstOrNull { it.name == "modifier" } ?: modifierParams.firstOrNull()
}

internal fun KtNamedFunction.hasModifierParameter(config: ComposeGuardConfig = ComposeGuardConfig.EMPTY): Boolean {
  return getModifierParameter(config) != null
}

internal fun KtNamedFunction.getLambdaParameters(): List<KtParameter> {
  return valueParameters.filter { param ->
    val typeText = param.typeReference?.text ?: return@filter false
    typeText.contains("->") || typeText.startsWith("@Composable")
  }
}

internal fun KtNamedFunction.getLastParameter(): KtParameter? {
  return valueParameters.lastOrNull()
}

internal fun KtParameter.isComposableLambda(config: ComposeGuardConfig = ComposeGuardConfig.EMPTY): Boolean {
  val typeText = typeReference?.text ?: return false
  // The arrow must be at the top level: `List<@Composable () -> Unit>` is a collection OF composable
  // lambdas, not itself a content slot, so its nested arrow must not make the whole parameter count.
  return (typeText.contains("@Composable") && typeText.containsTopLevelArrow()) ||
    config.isTreatedAsComposableLambda(typeText)
}

internal fun String.isLambdaTypeText(config: ComposeGuardConfig = ComposeGuardConfig.EMPTY): Boolean {
  return containsTopLevelArrow() || config.isTreatedAsLambda(this)
}

internal fun KtProperty.isCompositionLocal(): Boolean {
  // Inspect the actual factory call rather than substring-matching the initializer text, so a
  // string literal or callable reference that merely mentions the name (e.g.
  // `val msg = "use compositionLocalOf"`, `val f = ::compositionLocalOf`) is not misclassified.
  val initializer = initializer ?: return false
  val call = initializer as? KtCallExpression
    ?: (initializer as? KtDotQualifiedExpression)?.selectorExpression as? KtCallExpression
    ?: return false
  val callee = call.calleeExpression?.text ?: return false
  return callee == "compositionLocalOf" || callee == "staticCompositionLocalOf"
}

internal fun KtNamedFunction.findCallExpressions(): List<KtCallExpression> {
  val body = bodyExpression ?: bodyBlockExpression ?: return emptyList()
  return PsiTreeUtil.findChildrenOfType(body, KtCallExpression::class.java).toList()
}

internal fun KtNamedFunction.findDotQualifiedExpressions(): List<KtDotQualifiedExpression> {
  val body = bodyExpression ?: bodyBlockExpression ?: return emptyList()
  return PsiTreeUtil.findChildrenOfType(body, KtDotQualifiedExpression::class.java).toList()
}

internal fun KtNamedFunction.emitsComposableContent(config: ComposeGuardConfig = ComposeGuardConfig.EMPTY): Boolean {
  val body = bodyExpression ?: bodyBlockExpression ?: return false
  val calls = listOfNotNull(body as? KtCallExpression) +
    PsiTreeUtil.findChildrenOfType(body, KtCallExpression::class.java)

  return calls.any { call ->
    val callName = call.calleeExpression?.text ?: return@any false
    callName !in transparentComposableWrappers &&
      callName !in sideEffectComposables &&
      callName !in config.contentEmittersDenylist &&
      (callName.firstOrNull()?.isUpperCase() == true || callName in config.contentEmitters) &&
      call.isContentEmittingStatement()
  }
}

internal fun KtCallExpression.isContentEmittingStatement(): Boolean {
  var expr: KtExpression = this
  while (true) {
    when (val parent = expr.parent) {
      is KtParenthesizedExpression -> expr = parent
      is KtQualifiedExpression -> {
        if (parent.selectorExpression == expr) expr = parent else return false
      }
      is KtContainerNodeForControlStructureBody -> {
        expr = parent.parent as? KtExpression ?: return false
      }
      is KtWhenEntry -> expr = parent.parent as? KtExpression ?: return false
      is KtBlockExpression -> {
        val blockOwner = parent.parent
        if (blockOwner is KtFunctionLiteral) return !blockOwner.producesValue()
        if (blockOwner is KtContainerNodeForControlStructureBody || blockOwner is KtWhenEntry) {
          if (parent.statements.lastOrNull() != expr) return true
          expr = parent
          continue
        }
        return true
      }
      is KtNamedFunction -> return parent.bodyExpression == expr && parent.returnsUnit()
      else -> return false
    }
  }
}

private fun KtFunctionLiteral.producesValue(): Boolean {
  val lambda = parent as? KtLambdaExpression ?: return false
  val call = when (val argument = lambda.parent) {
    is KtLambdaArgument -> argument.parent as? KtCallExpression
    is KtValueArgument -> argument.parent?.parent as? KtCallExpression
    else -> null
  } ?: return false
  val callee = call.calleeExpression?.text ?: return false
  return callee in sideEffectComposables || callee in scopeFunctions || callee.startsWith("remember")
}

internal fun KtNamedFunction.getNameOrDefault(): String {
  return name ?: "<anonymous>"
}

internal fun KtAnnotationEntry.matchesName(vararg names: String): Boolean {
  val shortName = shortName?.asString() ?: return false
  return names.any { it == shortName }
}

internal fun PsiElement.getParentFunction(): KtNamedFunction? {
  return PsiTreeUtil.getParentOfType(this, KtNamedFunction::class.java)
}

/**
 * Maps each enclosing `if`/`when` to the specific branch this element lives in. Two elements that
 * share a conditional but map to different branches can never execute on the same composition pass.
 */
private fun PsiElement.conditionalBranches(): Map<PsiElement, PsiElement> {
  val branches = mutableMapOf<PsiElement, PsiElement>()
  var parent: PsiElement? = this.parent
  while (parent != null) {
    when (parent) {
      is KtIfExpression -> {
        val thenBranch = parent.then
        val elseBranch = parent.`else`
        when {
          thenBranch != null && PsiTreeUtil.isAncestor(thenBranch, this, false) ->
            branches[parent] = thenBranch
          elseBranch != null && PsiTreeUtil.isAncestor(elseBranch, this, false) ->
            branches[parent] = elseBranch
        }
      }
      is KtWhenExpression -> {
        parent.entries.firstOrNull { PsiTreeUtil.isAncestor(it, this, false) }
          ?.let { branches[parent] = it }
      }
    }
    parent = parent.parent
  }
  return branches
}

/** True when [a] and [b] sit in different branches of a shared `if`/`when`, so only one ever runs. */
internal fun arePsiMutuallyExclusive(a: PsiElement, b: PsiElement): Boolean {
  val aBranches = a.conditionalBranches()
  if (aBranches.isEmpty()) return false
  val bBranches = b.conditionalBranches()
  for ((conditional, aBranch) in aBranches) {
    val bBranch = bBranches[conditional] ?: continue
    if (aBranch != bBranch) return true
  }
  return false
}

/** True when at least two of [elements] can execute on the same pass (i.e. a genuine reuse). */
internal fun anyCoOccurringPair(elements: List<PsiElement>): Boolean {
  for (i in elements.indices) {
    for (j in i + 1 until elements.size) {
      if (!arePsiMutuallyExclusive(elements[i], elements[j])) return true
    }
  }
  return false
}

private val inherentlyMutableHeadTypes = setOf(
  "MutableList",
  "MutableSet",
  "MutableMap",
  "MutableCollection",
  "MutableIterable",
  "ArrayList",
  "HashMap",
  "HashSet",
  "LinkedHashMap",
  "LinkedHashSet",
)

internal fun String.isMutableType(): Boolean {
  val normalized = trim().removeSuffix("?").trim()
  // A *top-level* function type such as `() -> MutableList<T>` or `MutableList<T>.() -> Unit` passes
  // or receives a value but is not itself a mutable instance. An arrow nested inside type arguments
  // (e.g. `MutableMap<String, () -> Unit>`) does not make the parameter a function, so only a
  // bracket-depth-0 arrow exempts it.
  if (normalized.containsTopLevelArrow()) return false
  // Only the outermost type matters: `Wrapper<HashMap<..>>` is a stable wrapper, and observable
  // holders like `MutableStateFlow`/`MutableSharedFlow` are not the inherently-mutable collections
  // this rule targets. Anchoring on the head type avoids both false positives.
  val head = normalized.substringBefore("<").substringAfterLast(".").trim()
  return head in inherentlyMutableHeadTypes
}

/** True if the string contains a `->` that sits outside any `<...>` type-argument brackets. */
internal fun String.containsTopLevelArrow(): Boolean {
  var depth = 0
  var i = 0
  while (i < length) {
    if (this[i] == '-' && i + 1 < length && this[i + 1] == '>') {
      if (depth == 0) return true
      i += 2
      continue
    }
    when (this[i]) {
      '<' -> depth++
      '>' -> if (depth > 0) depth--
    }
    i++
  }
  return false
}

internal fun String.isStandardCollection(): Boolean {
  val cleanType = this.substringBefore("<").trim()
  return cleanType in setOf("List", "Set", "Map", "Collection", "Iterable")
}

internal fun String.toPascalCase(): String {
  return if (isNotEmpty()) {
    this[0].uppercaseChar() + substring(1)
  } else {
    this
  }
}

internal fun String.toCamelCase(): String {
  return if (isNotEmpty()) {
    this[0].lowercaseChar() + substring(1)
  } else {
    this
  }
}
