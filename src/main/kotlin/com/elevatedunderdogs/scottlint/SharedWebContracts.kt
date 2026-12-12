package com.elevatedunderdogs.scottlint

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import io.gitlab.arturbosch.detekt.api.config
import org.jetbrains.kotlin.com.intellij.psi.PsiElement
import org.jetbrains.kotlin.psi.KtAnnotationEntry
import org.jetbrains.kotlin.psi.KtBinaryExpression
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtQualifiedExpression
import org.jetbrains.kotlin.psi.KtStringTemplateExpression
import org.jetbrains.kotlin.psi.KtTreeVisitorVoid

internal class SharedWebContracts(config: Config) : Rule(config) {
    override val issue =
        Issue(javaClass.simpleName, Severity.Defect, "Use shared contracts for first-party requests.", Debt.TWENTY_MINS)

    private val ownedHosts: List<String> by config(emptyList())
    private val ownedBaseExpressions: List<String> by config(emptyList())
    private val allowedPaths: List<String> by config(listOf("/health"))
    private val checkKtorRoutes: Boolean by config(false)
    private val checkRetrofitRoutes: Boolean by config(false)

    override fun visitKtFile(file: KtFile) {
        val addresses = WebAddresses(ownedHosts, ownedBaseExpressions)
        val imports = file.importDirectives.mapNotNull { it.importPath }
        val ktorNames =
            imports.filter { import ->
                import.pathStr.startsWith("io.ktor.server.routing.") &&
                    (import.isAllUnder || import.fqName.shortName().asString() in KTOR_ROUTE_NAMES)
            }
        val retrofitNames =
            imports.filter { import ->
                import.pathStr.startsWith("retrofit2.http.") &&
                    (import.isAllUnder || import.fqName.shortName().asString() in HTTP_METHODS)
            }

        file.accept(
            object : KtTreeVisitorVoid() {
                override fun visitStringTemplateExpression(expression: KtStringTemplateExpression) {
                    super.visitStringTemplateExpression(expression)
                    reportPath(expression, addresses.ownedAddress(expression))
                }

                override fun visitBinaryExpression(expression: KtBinaryExpression) {
                    super.visitBinaryExpression(expression)
                    if (!isEndpoint(addresses.ownedAddress(expression.left))) {
                        reportPath(expression, addresses.ownedAddress(expression))
                    }
                }

                override fun visitQualifiedExpression(expression: KtQualifiedExpression) {
                    super.visitQualifiedExpression(expression)
                    val method = (expression.selectorExpression as? KtCallExpression)?.calleeExpression?.text
                    if (method !in PATH_METHODS || isEndpoint(addresses.ownedAddress(expression.receiverExpression))) return
                    reportPath(expression, addresses.ownedAddress(expression))
                }

                override fun visitCallExpression(expression: KtCallExpression) {
                    super.visitCallExpression(expression)
                    if (!checkKtorRoutes) return
                    val name = expression.calleeExpression?.text ?: return
                    val imported = ktorNames.any { it.isAllUnder && name in KTOR_ROUTE_NAMES || it.importedName?.asString() == name }
                    if (!imported) return
                    reportPath(expression, routePath(expression.valueArguments.firstOrNull()?.getArgumentExpression()))
                }

                override fun visitAnnotationEntry(annotationEntry: KtAnnotationEntry) {
                    super.visitAnnotationEntry(annotationEntry)
                    if (!checkRetrofitRoutes) return
                    val name = annotationEntry.shortName?.asString() ?: return
                    val imported = retrofitNames.any { it.isAllUnder && name in HTTP_METHODS || it.importedName?.asString() == name }
                    if (!imported) return
                    reportPath(annotationEntry, routePath(annotationEntry.valueArguments.firstOrNull()?.getArgumentExpression()))
                }
            },
        )
    }

    private fun routePath(element: KtExpression?): String? {
        val literal = element as? KtStringTemplateExpression ?: return null
        if (literal.hasInterpolation()) return null
        val text = literal.entries.joinToString("") { it.text }
        if ("://" in text || text.startsWith("//")) return null
        return "/" + text.trimStart('/')
    }

    private fun isEndpoint(path: String?): Boolean =
        !path.isNullOrBlank() && path != "/" &&
            allowedPaths.none { allowed -> path == allowed || path.startsWith(allowed.trimEnd('/') + "/") }

    private fun reportPath(
        element: PsiElement,
        path: String?,
    ) {
        if (isEndpoint(path)) {
            report(CodeSmell(issue, Entity.from(element), "Use the shared contract for first-party path '$path'."))
        }
    }

    private companion object {
        val PATH_METHODS =
            setOf("resolve", "addPathSegment", "addPathSegments", "addEncodedPathSegment", "addEncodedPathSegments", "encodedPath")
        val KTOR_ROUTE_NAMES = setOf("route", "get", "post", "put", "patch", "delete", "head", "options")
        val HTTP_METHODS = setOf("GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS")
    }
}
