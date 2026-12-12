package com.elevatedunderdogs.scottlint

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.psi.KtObjectDeclaration
import org.jetbrains.kotlin.psi.KtProperty

internal class MutableSingleton(config: Config) : Rule(config) {
    override val issue =
        Issue(javaClass.simpleName, Severity.Maintainability, "Keep mutable state in an owned instance.", Debt.TWENTY_MINS)

    override fun visitObjectDeclaration(declaration: KtObjectDeclaration) {
        super.visitObjectDeclaration(declaration)
        if (declaration.isObjectLiteral()) return
        val state =
            declaration.declarations.filterIsInstance<KtProperty>().firstOrNull { property ->
                property.isVar && property.receiverTypeReference == null && (
                    property.hasInitializer() || property.hasDelegate() ||
                        property.getter?.hasBody() != true
                )
            } ?: return
        report(CodeSmell(issue, Entity.from(state), "Move mutable singleton state into an instance with an explicit owner."))
    }
}
