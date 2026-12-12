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
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtQualifiedExpression
import org.jetbrains.kotlin.psi.KtThisExpression

internal class ShallowCallStack(config: Config) : Rule(config) {
    override val issue =
        Issue(javaClass.simpleName, Severity.Maintainability, "Keep same-class call chains shallow.", Debt.TWENTY_MINS)

    private val maxDepth: Int by config(DEFAULT_DEPTH)
    private val viewModelsOnly: Boolean by config(true)

    override fun visitClass(klass: KtClass) {
        super.visitClass(klass)
        if (viewModelsOnly && klass.name?.endsWith("ViewModel") != true) return
        val members = klass.declarations.filterIsInstance<KtNamedFunction>().filter { it.receiverTypeReference == null }
        val byName = members.groupBy { it.name }
        val graph = members.associateWith { member -> directCallees(member, byName) }

        for (member in members) {
            val path = excessiveChain(member, graph, listOf(member)) ?: continue
            val chain = path.joinToString(" -> ") { it.name.orEmpty() }
            report(CodeSmell(issue, Entity.from(member), "Call chain exceeds $maxDepth edges: $chain."))
        }
    }

    private fun directCallees(
        member: KtNamedFunction,
        byName: Map<String?, List<KtNamedFunction>>,
    ): Set<KtNamedFunction> {
        val body = member.bodyExpression ?: return emptySet()
        return PsiTreeUtil.collectElementsOfType(body, KtCallExpression::class.java).mapNotNull { call ->
            val owner = PsiTreeUtil.getParentOfType(call, KtNamedFunction::class.java)
            val qualified = (call.parent as? KtQualifiedExpression)?.takeIf { it.selectorExpression == call }
            val receiver = qualified?.receiverExpression as? KtThisExpression
            val local = qualified == null || receiver != null && receiver.getLabelName() == null
            val name = (call.calleeExpression as? KtNameReferenceExpression)?.getReferencedName()
            if (owner != member || !local) return@mapNotNull null
            byName[name]?.singleOrNull { it.accepts(call) }
        }.toSet()
    }

    private fun KtNamedFunction.accepts(call: KtCallExpression): Boolean {
        val labels = call.valueArguments.mapNotNull { it.getArgumentName()?.asName?.asString() }
        val argumentCount = call.valueArguments.size
        val required = valueParameters.count { !it.hasDefaultValue() && !it.isVarArg }
        return argumentCount >= required &&
            (argumentCount <= valueParameters.size || valueParameters.any { it.isVarArg }) &&
            labels.all { label -> valueParameters.any { it.name == label } }
    }

    private fun excessiveChain(
        current: KtNamedFunction,
        graph: Map<KtNamedFunction, Set<KtNamedFunction>>,
        path: List<KtNamedFunction>,
    ): List<KtNamedFunction>? {
        if (path.lastIndex > maxDepth) return path
        return graph.getValue(current).asSequence()
            .filterNot { it in path }
            .firstNotNullOfOrNull { excessiveChain(it, graph, path + it) }
    }

    private companion object {
        const val DEFAULT_DEPTH = 3
    }
}
