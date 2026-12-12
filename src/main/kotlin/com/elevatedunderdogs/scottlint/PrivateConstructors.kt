package com.elevatedunderdogs.scottlint

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtClass

internal class PrivateConstructors(config: Config) : Rule(config) {
    override val issue =
        Issue(javaClass.simpleName, Severity.Style, "Prefer instantiable classes over singleton-style construction.", Debt.TEN_MINS)

    override fun visitClass(klass: KtClass) {
        super.visitClass(klass)
        if (klass.isEnum() || klass.isSealed() || klass.isAnnotation()) return

        val constructors = listOfNotNull(klass.primaryConstructor) + klass.secondaryConstructors
        if (constructors.isNotEmpty() && constructors.all { it.hasModifier(KtTokens.PRIVATE_KEYWORD) }) {
            report(CodeSmell(issue, Entity.from(klass), "Avoid declaring every constructor private."))
        }
    }
}
