package com.elevatedunderdogs.scottlint

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.psi.KtCallableDeclaration
import org.jetbrains.kotlin.psi.KtClass

internal class SingleInterfaceMember(config: Config) : Rule(config) {
    override val issue =
        Issue(javaClass.simpleName, Severity.Maintainability, "Prefer focused interfaces.", Debt.TWENTY_MINS)

    override fun visitClass(klass: KtClass) {
        super.visitClass(klass)
        if (klass.isInterface() && klass.declarations.count { it is KtCallableDeclaration } > 1) {
            report(CodeSmell(issue, Entity.from(klass), "An interface should declare at most one callable member."))
        }
    }
}
