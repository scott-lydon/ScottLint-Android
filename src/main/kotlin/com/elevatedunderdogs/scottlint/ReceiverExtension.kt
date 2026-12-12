package com.elevatedunderdogs.scottlint

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtBlockExpression
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtQualifiedExpression
import org.jetbrains.kotlin.psi.KtThisExpression

internal class ReceiverExtension(config: Config) : Rule(config) {
    override val issue =
        Issue(javaClass.simpleName, Severity.Style, "Consider an extension for receiver-only operations.", Debt.TEN_MINS)

    override fun visitNamedFunction(function: KtNamedFunction) {
        super.visitNamedFunction(function)
        if (function.receiverTypeReference != null || function.isLocal || function.hasModifier(KtTokens.OVERRIDE_KEYWORD)) return
        val body = function.bodyExpression ?: return
        val parameter = function.valueParameters.singleOrNull()?.name
        val receiver = parameter?.takeIf { usesOnlyReceiver(listOf(body), it) } ?: localReceiverIn(body)
        if (receiver != null) reportCandidate(function, receiver)
    }

    private fun localReceiverIn(body: KtExpression): String? {
        val statements = (body as? KtBlockExpression)?.statements.orEmpty()
        val declaration = statements.firstOrNull() as? KtProperty ?: return null
        return declaration.name?.takeIf { name ->
            !declaration.isVar && declaration.hasInitializer() && usesOnlyReceiver(statements.drop(1), name)
        }
    }

    private fun usesOnlyReceiver(
        expressions: List<KtExpression>,
        name: String,
    ): Boolean {
        if (expressions.any { PsiTreeUtil.collectElementsOfType(it, KtThisExpression::class.java).isNotEmpty() }) return false
        val references = expressions.flatMap { PsiTreeUtil.collectElementsOfType(it, KtNameReferenceExpression::class.java) }
        val freeReferences = references.filterNot(::isMemberSelector)
        return freeReferences.size >= 2 && freeReferences.all { it.isReceiverReference(name) }
    }

    private fun reportCandidate(
        function: KtNamedFunction,
        receiver: String,
    ) {
        report(CodeSmell(issue, Entity.from(function), "Move the receiver-only operation to an extension on $receiver's type."))
    }

    private fun isMemberSelector(reference: KtNameReferenceExpression): Boolean {
        val call = reference.parent as? KtCallExpression
        val selector: KtExpression = if (call?.calleeExpression == reference) call else reference
        return (selector.parent as? KtQualifiedExpression)?.selectorExpression == selector
    }

    private fun KtNameReferenceExpression.isReceiverReference(receiver: String): Boolean =
        getReferencedName() == receiver && (parent as? KtQualifiedExpression)?.receiverExpression == this
}
