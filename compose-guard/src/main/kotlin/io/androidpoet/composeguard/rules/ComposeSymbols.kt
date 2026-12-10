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

import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.roots.ProjectFileIndex
import com.intellij.psi.PsiClass
import com.intellij.psi.PsiCompiledElement
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiMethod
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import org.jetbrains.kotlin.asJava.toLightMethods
import org.jetbrains.kotlin.idea.references.mainReference
import org.jetbrains.kotlin.psi.KtAnnotated
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtConstructor
import org.jetbrains.kotlin.psi.KtElement
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtLambdaArgument
import org.jetbrains.kotlin.psi.KtLambdaExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtNullableType
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtPropertyAccessor
import org.jetbrains.kotlin.psi.KtSimpleNameExpression
import org.jetbrains.kotlin.psi.KtTypeReference
import org.jetbrains.kotlin.psi.KtUserType
import org.jetbrains.kotlin.psi.KtValueArgument

/**
 * Identity and resolution of Compose symbols.
 *
 * Two levels, cheapest first:
 * 1. [refersTo] decides whether a written name means a Compose symbol by reading the file's imports,
 *    so an import alias is followed and a same-named class imported from elsewhere is not mistaken
 *    for Compose's.
 * 2. [resolveTarget] follows a reference to its declaration, for rules that need to know what a call
 *    actually invokes. An unresolved reference yields null and callers must treat that as "unknown".
 */
internal object ComposeNames {
  const val COMPOSABLE = "androidx.compose.runtime.Composable"
  const val READ_ONLY_COMPOSABLE = "androidx.compose.runtime.ReadOnlyComposable"
  const val NON_RESTARTABLE_COMPOSABLE = "androidx.compose.runtime.NonRestartableComposable"
  const val MODIFIER = "androidx.compose.ui.Modifier"
  const val STATE = "androidx.compose.runtime.State"
  const val MUTABLE_STATE = "androidx.compose.runtime.MutableState"
}

/** Explicit (non-star) imports of this file, keyed by the name each one is visible under. */
internal fun KtFile.explicitImports(): Map<String, String> {
  return CachedValuesManager.getCachedValue(this) {
    val imports = importDirectives
      .filterNot { it.isAllUnder }
      .mapNotNull { directive ->
        val fqName = directive.importedFqName?.asString() ?: return@mapNotNull null
        (directive.aliasName ?: fqName.substringAfterLast('.')) to fqName
      }
      .toMap()
    CachedValueProvider.Result.create(imports, this)
  }
}

/**
 * True when this type is written as [fqName]: fully qualified, through an explicit import (aliased
 * or not), or by its short name when no explicit import claims that name.
 */
internal fun KtTypeReference.refersTo(fqName: String): Boolean {
  var element = typeElement
  while (element is KtNullableType) element = element.innerType
  val userType = element as? KtUserType ?: return false
  val name = userType.referencedName ?: return false
  val qualifier = userType.qualifier?.text
  if (qualifier != null) {
    val written = "$qualifier.$name"
    return fqName == written || fqName.endsWith(".$written")
  }
  val imported = containingKtFile.explicitImports()[name]
  if (imported != null) return imported == fqName
  return name == fqName.substringAfterLast('.')
}

internal fun KtAnnotated.hasAnnotation(fqName: String): Boolean {
  return annotationEntries.any { it.typeReference?.refersTo(fqName) == true }
}

/** The declaration a call or name refers to, or null when it cannot be resolved right now. */
internal fun KtElement.resolveTarget(): PsiElement? {
  val reference = when (this) {
    is KtCallExpression -> calleeExpression as? KtSimpleNameExpression
    is KtSimpleNameExpression -> this
    else -> null
  } ?: return null
  return try {
    reference.mainReference.resolve()
  } catch (e: ProcessCanceledException) {
    throw e
  } catch (e: Exception) {
    null
  }
}

internal fun PsiElement.isFromLibrary(): Boolean {
  if (this is PsiCompiledElement) return true
  val file = containingFile ?: return false
  if ((file as? KtFile)?.isCompiled == true) return true
  val virtualFile = file.virtualFile ?: return false
  return ProjectFileIndex.getInstance(project).isInLibrary(virtualFile)
}

private fun KtTypeReference.isComposableFunctionType(): Boolean = text.contains("@Composable")

/** Whether invoking this declaration is a composable call; null when that cannot be told. */
internal fun PsiElement.isComposableWhenCalled(): Boolean? = when (this) {
  is KtNamedFunction -> isComposable()
  is KtParameter -> typeReference?.isComposableFunctionType()
  is KtProperty -> typeReference?.isComposableFunctionType()
  is KtClassOrObject, is KtConstructor<*>, is PsiMethod, is PsiClass -> false
  else -> null
}

internal fun KtProperty.getterHasAnnotation(fqName: String): Boolean {
  if (getter?.hasAnnotation(fqName) == true) return true
  return annotationEntries.any {
    it.useSiteTarget?.text == "get" && it.typeReference?.refersTo(fqName) == true
  }
}

private const val COMPOSER = "androidx.compose.runtime.Composer"

/**
 * Whether reading this property is a composable call. Source declarations carry the annotation on
 * the getter; for a compiled library the JVM getter taking a `Composer` is the reliable sign.
 */
internal fun KtProperty.hasComposableGetter(): Boolean {
  if (getterHasAnnotation(ComposeNames.COMPOSABLE)) return true
  if (!isFromLibrary()) return false
  return try {
    toLightMethods().any { method -> method.parameterList.parameters.any { it.type.canonicalText == COMPOSER } }
  } catch (e: ProcessCanceledException) {
    throw e
  } catch (e: Exception) {
    false
  }
}

internal fun PsiElement.isReadOnlyComposableDeclaration(): Boolean = when (this) {
  is KtProperty -> getterHasAnnotation(ComposeNames.READ_ONLY_COMPOSABLE)
  is KtAnnotated -> hasAnnotation(ComposeNames.READ_ONLY_COMPOSABLE)
  else -> false
}

/** The parameter of [function] that [argument] of this call is bound to, or null when ambiguous. */
internal fun KtCallExpression.parameterFor(argument: KtValueArgument, function: KtNamedFunction): KtParameter? {
  val parameters = function.valueParameters
  val argumentName = argument.getArgumentName()?.asName?.asString()
  if (argumentName != null) return parameters.firstOrNull { it.name == argumentName }
  if (argument is KtLambdaArgument) return parameters.lastOrNull()
  val index = valueArguments.indexOf(argument)
  if (index < 0 || valueArguments.take(index).any { it.isNamed() }) return null
  val varargIndex = parameters.indexOfFirst { it.isVarArg }
  if (varargIndex in 0..index) return null
  return parameters.getOrNull(index)
}

private val eagerScopeFunctions = setOf("let", "run", "with", "apply", "also", "takeIf", "takeUnless")

/** The call this lambda is passed to, with the argument that carries it. */
internal fun KtLambdaExpression.enclosingCallArgument(): Pair<KtCallExpression, KtValueArgument>? {
  val argument = parent as? KtValueArgument ?: return null
  val call = when (argument) {
    is KtLambdaArgument -> argument.parent
    else -> argument.parent?.parent
  } as? KtCallExpression ?: return null
  return call to argument
}

/** A lambda that a stdlib scope function runs immediately, in place. */
internal fun KtLambdaExpression.isEagerScopeLambda(): Boolean {
  val (call, _) = enclosingCallArgument() ?: return false
  return call.calleeExpression?.text in eagerScopeFunctions
}

/**
 * Whether the body of this lambda is a composable scope. Decided from the declared parameter type
 * when the call resolves; otherwise a PascalCase call's trailing or non-`on…` lambda is assumed to
 * be content, matching how the other rules recognise emitters.
 */
internal fun KtLambdaExpression.isComposableLambda(): Boolean {
  val (call, argument) = enclosingCallArgument()
    ?: return (parent as? KtProperty)?.typeReference?.isComposableFunctionType() == true
  val target = call.resolveTarget()
  if (target is KtNamedFunction) {
    val parameter = call.parameterFor(argument, target)
    if (parameter != null) return parameter.typeReference?.isComposableFunctionType() == true
  }
  val callee = call.calleeExpression?.text ?: return false
  if (callee.firstOrNull()?.isUpperCase() != true || callee in nonEmittingEffectComposables) return false
  val argumentName = argument.getArgumentName()?.asName?.asString()
  return if (argumentName == null) argument is KtLambdaArgument else !argumentName.startsWith("on")
}

/**
 * Every element this one evaluates as part of its own execution: nested functions, classes and
 * accessors are skipped, and a lambda is entered only when [enterLambda] says it runs in place.
 *
 * Built eagerly rather than with `sequence { }`: the plugin runs on the IDE's own Kotlin runtime, and
 * the coroutine support classes a newer compiler emits for suspending builders are not in older IDEs.
 */
internal fun PsiElement.eagerDescendants(
  enterLambda: (KtLambdaExpression) -> Boolean = { it.isEagerScopeLambda() },
): List<PsiElement> {
  val descendants = mutableListOf<PsiElement>()
  fun visit(element: PsiElement) {
    for (child in element.children) {
      if (child is KtNamedFunction || child is KtPropertyAccessor || child is KtClassOrObject) continue
      if (child is KtLambdaExpression && !enterLambda(child)) continue
      descendants.add(child)
      visit(child)
    }
  }
  visit(this)
  return descendants
}

private val stateFactoryCallee = Regex("mutable(Int|Long|Float|Double)?StateOf|rememberUpdatedState|derivedStateOf|computedStateOf")

/** `var x by remember { mutableStateOf(..) }` and friends: a property delegated to snapshot state. */
internal fun KtProperty.isDelegatedToComposeState(): Boolean {
  val delegate = delegateExpression ?: return false
  val calls = listOfNotNull(delegate as? KtCallExpression) +
    com.intellij.psi.util.PsiTreeUtil.findChildrenOfType(delegate, KtCallExpression::class.java)
  return calls.any { call -> call.calleeExpression?.text?.let(stateFactoryCallee::matches) == true }
}
