package com.elevatedunderdogs.scottlint

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import io.gitlab.arturbosch.detekt.api.config
import org.jetbrains.kotlin.psi.KtStringTemplateExpression
import java.net.URI

internal class SharedWebContracts(config: Config) : Rule(config) {
    override val issue =
        Issue(javaClass.simpleName, Severity.Defect, "Build first-party requests through SwiftContracts.", Debt.TWENTY_MINS)

    private val ownedHosts: List<String> by config(emptyList())
    private val allowedPaths: List<String> by config(emptyList())

    override fun visitStringTemplateExpression(expression: KtStringTemplateExpression) {
        super.visitStringTemplateExpression(expression)
        val literalPrefix = expression.text.removePrefix("\"\"\"").removePrefix("\"").substringBefore('$').trimEnd('"')
        val url = runCatching { URI(literalPrefix) }.getOrNull() ?: return
        val path = url.path.orEmpty()
        val firstParty = url.scheme in WEB_SCHEMES && url.host?.lowercase() in ownedHosts
        val isEndpoint = path.isNotBlank() && path != "/"
        if (!firstParty || !isEndpoint || path in allowedPaths) return
        report(CodeSmell(issue, Entity.from(expression), "Use the shared request contract for first-party path '$path'."))
    }

    private companion object {
        val WEB_SCHEMES = setOf("http", "https", "ws", "wss")
    }
}
