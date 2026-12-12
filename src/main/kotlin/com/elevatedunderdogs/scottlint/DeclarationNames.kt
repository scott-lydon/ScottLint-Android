package com.elevatedunderdogs.scottlint

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtDestructuringDeclarationEntry
import org.jetbrains.kotlin.psi.KtNamedDeclaration
import org.jetbrains.kotlin.psi.KtProperty

internal class DeclarationNames(config: Config) : Rule(config) {
    override val issue = Issue(javaClass.simpleName, Severity.Style, "Name declarations by their role.", Debt.FIVE_MINS)

    override fun visitClass(klass: KtClass) {
        super.visitClass(klass)
        val name = klass.name?.lowercase() ?: return
        val term =
            when {
                "coordinator" in name -> "coordinator"
                "factory" in name -> "factory"
                klass.isInterface() -> listOf("adapter", "adaptor", "protocol").firstOrNull { it in name }
                else -> null
            }
        if (term != null) flag(klass, term)
    }

    override fun visitProperty(property: KtProperty) {
        super.visitProperty(property)
        checkVariable(property)
    }

    override fun visitDestructuringDeclarationEntry(multiDeclarationEntry: KtDestructuringDeclarationEntry) {
        super.visitDestructuringDeclarationEntry(multiDeclarationEntry)
        checkVariable(multiDeclarationEntry)
    }

    private fun checkVariable(declaration: KtNamedDeclaration) {
        val name = declaration.name?.lowercase() ?: return
        if (name == "forbidden" || name.startsWith("coordinator") || name.startsWith("build")) flag(declaration, name)
    }

    private fun flag(
        declaration: KtNamedDeclaration,
        term: String,
    ) {
        report(CodeSmell(issue, Entity.from(declaration), "Choose a name that describes this role without '$term'."))
    }
}
