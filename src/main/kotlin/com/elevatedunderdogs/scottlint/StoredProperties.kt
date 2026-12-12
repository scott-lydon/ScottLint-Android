package com.elevatedunderdogs.scottlint

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import io.gitlab.arturbosch.detekt.api.config
import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtProperty

internal class StoredProperties(config: Config) : Rule(config) {
    override val issue =
        Issue(javaClass.simpleName, Severity.Maintainability, "Model state only where it is needed.", Debt.TWENTY_MINS)

    private val exemptSupertypes: List<String> by config(
        listOf("Activity", "Application", "ContentProvider", "FileProvider", "Fragment", "Migration", "Service", "Worker"),
    )

    override fun visitClass(klass: KtClass) {
        super.visitClass(klass)
        if (klass.isInterface() || klass.isEnum() || klass.isAnnotation()) return
        if (klass.isSealed() || klass.isClosedVariant()) return
        if (klass.extendsAndroidReceiver()) return
        if (klass.hasModifier(KtTokens.VALUE_KEYWORD) || klass.hasModifier(KtTokens.ABSTRACT_KEYWORD)) return
        if (klass.superTypeListEntries.any { entry -> exemptSupertypes.any { entry.simpleTypeName().endsWith(it) } }) return
        val count =
            klass.primaryConstructorParameters.count { it.hasValOrVar() } +
                klass.declarations.filterIsInstance<KtProperty>().count(::storesState)
        if (count < 2) {
            report(CodeSmell(issue, Entity.from(klass), "Classes should have at least two stored properties."))
        }
    }

    private fun storesState(property: KtProperty): Boolean =
        property.receiverTypeReference == null &&
            !property.hasModifier(KtTokens.ABSTRACT_KEYWORD) &&
            (
                property.hasInitializer() || property.hasDelegate() || property.getter?.hasBody() != true ||
                    property.accessors.any { accessor ->
                        PsiTreeUtil.findChildrenOfType(accessor, KtNameReferenceExpression::class.java)
                            .any { it.getReferencedName() == "field" }
                    }
            )
}
