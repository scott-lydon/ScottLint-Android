package com.elevatedunderdogs.scottlint

import org.jetbrains.kotlin.com.intellij.psi.PsiElement
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtBinaryExpression
import org.jetbrains.kotlin.psi.KtBlockExpression
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtDeclarationContainer
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtLiteralStringTemplateEntry
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtParenthesizedExpression
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtQualifiedExpression
import org.jetbrains.kotlin.psi.KtStringTemplateExpression
import java.net.URI

internal class WebAddresses(
    private val ownedHosts: List<String>,
    private val ownedBaseExpressions: List<String>,
) {
    fun ownedAddress(expression: KtExpression?): String? {
        if (expression == null) return null
        val value = resolve(expression, emptySet()) ?: return null
        val uri = runCatching { URI(value) }.getOrNull() ?: return null
        val host = uri.host?.lowercase() ?: return null
        return uri.rawPath?.takeIf { uri.scheme?.lowercase() in SCHEMES && (host in ownedHosts || host == CONFIGURED_BASE) }
    }

    private fun resolve(
        expression: KtExpression,
        visited: Set<PsiElement>,
    ): String? =
        when (expression) {
            is KtStringTemplateExpression -> template(expression, visited)
            is KtBinaryExpression -> concatenate(expression, visited)
            is KtQualifiedExpression -> qualified(expression, visited)
            is KtCallExpression -> wrappedAddress(expression, visited)
            is KtNameReferenceExpression -> reference(expression, visited)
            is KtParenthesizedExpression -> expression.expression?.let { resolve(it, visited) }
            else -> null
        }

    private fun template(
        expression: KtStringTemplateExpression,
        visited: Set<PsiElement>,
    ): String =
        buildString {
            for (entry in expression.entries) {
                if (entry is KtLiteralStringTemplateEntry) {
                    append(entry.text)
                } else {
                    val value = entry.expression?.let { resolve(it, visited) }
                    append(value ?: DYNAMIC_SEGMENT)
                }
            }
        }

    private fun concatenate(
        expression: KtBinaryExpression,
        visited: Set<PsiElement>,
    ): String? {
        if (expression.operationToken != KtTokens.PLUS) return null
        val prefix = expression.left?.let { resolve(it, visited) } ?: return null
        val suffix = expression.right?.let { resolve(it, visited) }
        return prefix + (suffix ?: DYNAMIC_SEGMENT)
    }

    private fun qualified(
        expression: KtQualifiedExpression,
        visited: Set<PsiElement>,
    ): String? {
        if (expression.text in ownedBaseExpressions) return "https://$CONFIGURED_BASE"
        val call = expression.selectorExpression as? KtCallExpression ?: return null
        val base = resolve(expression.receiverExpression, visited) ?: return null
        val argument = call.valueArguments.firstOrNull()?.getArgumentExpression()?.let { resolve(it, visited) }
        return when (call.calleeExpression?.text) {
            "toHttpUrl", "toHttpUrlOrNull", "toUri", "newBuilder", "build" -> base
            "trimEnd" -> base.trimEnd('/')
            "resolve", "addPathSegment", "addPathSegments", "addEncodedPathSegment", "addEncodedPathSegments" ->
                base.trimEnd('/') + "/" + (argument ?: DYNAMIC_SEGMENT).trimStart('/')
            "encodedPath" -> runCatching { URI(base).resolve(argument ?: DYNAMIC_SEGMENT).toString() }.getOrNull()
            else -> null
        }
    }

    private fun wrappedAddress(
        call: KtCallExpression,
        visited: Set<PsiElement>,
    ): String? {
        if (call.calleeExpression?.text !in setOf("URI", "URL", "Uri", "parse")) return null
        val argument = call.valueArguments.singleOrNull()?.getArgumentExpression() ?: return null
        return resolve(argument, visited)
    }

    private fun reference(
        expression: KtNameReferenceExpression,
        visited: Set<PsiElement>,
    ): String? {
        val name = expression.getReferencedName()
        val declared = declarationAt(expression, name)
        return when {
            declared is KtProperty && !declared.isVar && declared !in visited ->
                declared.initializer?.let { resolve(it, visited + declared) }
            declared is KtParameter && declared !in visited ->
                declared.defaultValue?.let { resolve(it, visited + declared) }
            declared == null && name in ownedBaseExpressions -> "https://$CONFIGURED_BASE"
            else -> null
        }
    }

    private fun declarationAt(
        expression: KtExpression,
        name: String,
    ): PsiElement? {
        var scope = expression.parent
        while (scope != null) {
            val match: PsiElement? =
                when (scope) {
                    is KtBlockExpression ->
                        scope.statements.filterIsInstance<KtProperty>().lastOrNull {
                            it.name == name && it.textOffset < expression.textOffset
                        }
                    is KtNamedFunction -> scope.valueParameters.firstOrNull { it.name == name }
                    is KtClass ->
                        scope.declarations.filterIsInstance<KtProperty>().firstOrNull { it.name == name }
                            ?: scope.primaryConstructorParameters.firstOrNull { it.name == name }
                    is KtDeclarationContainer -> scope.declarations.filterIsInstance<KtProperty>().firstOrNull { it.name == name }
                    else -> null
                }
            if (match != null) return match
            scope = scope.parent
        }
        return null
    }

    private companion object {
        const val CONFIGURED_BASE = "scottlint-owned.invalid"
        const val DYNAMIC_SEGMENT = "__dynamic__"
        val SCHEMES = setOf("http", "https", "ws", "wss")
    }
}
