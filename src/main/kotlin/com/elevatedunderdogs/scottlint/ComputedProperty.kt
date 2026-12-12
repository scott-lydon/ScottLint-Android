package com.elevatedunderdogs.scottlint

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtNamedFunction

internal class ComputedProperty(config: Config) : Rule(config) {
    override val issue =
        Issue(javaClass.simpleName, Severity.Style, "Use a property for a parameterless value.", Debt.FIVE_MINS)

    override fun visitNamedFunction(function: KtNamedFunction) {
        super.visitNamedFunction(function)
        val type = function.typeReference?.text?.removePrefix("kotlin.") ?: return
        if (type in NON_VALUE_TYPES || function.valueParameters.isNotEmpty() || function.typeParameters.isNotEmpty()) return
        val frameworkEntry = function.annotationEntries.any { it.shortName?.asString() in EXEMPT_ANNOTATIONS }
        if (function.isLocal || function.name == "main" || frameworkEntry) return
        if (METHOD_MODIFIERS.any(function::hasModifier)) return
        report(CodeSmell(issue, Entity.from(function), "Consider a read-only property for ${function.name}."))
    }

    private companion object {
        val NON_VALUE_TYPES = setOf("Unit", "Nothing", "Nothing?")
        val EXEMPT_ANNOTATIONS = setOf("Composable", "JvmStatic", "Test")
        val METHOD_MODIFIERS =
            setOf(
                KtTokens.OVERRIDE_KEYWORD,
                KtTokens.SUSPEND_KEYWORD,
                KtTokens.OPERATOR_KEYWORD,
                KtTokens.INFIX_KEYWORD,
                KtTokens.EXTERNAL_KEYWORD,
                KtTokens.ACTUAL_KEYWORD,
                KtTokens.EXPECT_KEYWORD,
            )
    }
}
