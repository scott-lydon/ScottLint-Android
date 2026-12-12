package com.elevatedunderdogs.scottlint

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtFile

internal class OneTypePerFile(config: Config) : Rule(config) {
    override val issue =
        Issue(javaClass.simpleName, Severity.Maintainability, "Declare one top-level type per file.", Debt.TWENTY_MINS)

    override fun visitKtFile(file: KtFile) {
        val types = file.declarations.filterIsInstance<KtClassOrObject>()
        val extra = types.getOrNull(1) ?: return
        if (!isInterfaceComposition(types)) {
            report(CodeSmell(issue, Entity.from(extra), "Move additional top-level types to their own files."))
        }
    }

    private fun isInterfaceComposition(types: List<KtClassOrObject>): Boolean {
        if (types.any { it !is KtClass || !it.isInterface() }) return false
        val names = types.mapNotNull { it.name }.toSet()
        return types.any { composite ->
            val required = names - composite.name
            required.size > 1 && composite.superTypeListEntries.map { it.simpleTypeName() }.containsAll(required)
        }
    }
}
