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
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import kotlin.math.roundToInt

internal class RecursiveNames(config: Config) : Rule(config) {
    override val issue =
        Issue(javaClass.simpleName, Severity.Style, "Give related functions distinct names.", Debt.TEN_MINS)

    override fun visitKtFile(file: KtFile) {
        val functions =
            PsiTreeUtil.findChildrenOfType(file, KtNamedFunction::class.java)
                .filterNot { it.hasModifier(KtTokens.OVERRIDE_KEYWORD) || it.hasModifier(KtTokens.EXTERNAL_KEYWORD) }
                .mapNotNull { declaration ->
                    declaration.name?.let { Function(declaration, it, directCalls(declaration)) }
                }
                .sortedBy { it.declaration.textOffset }

        for ((index, function) in functions.withIndex()) {
            val match =
                functions.asSequence().take(index)
                    .filter { earlier -> earlier.name != function.name && earlier.declaration.parent == function.declaration.parent }
                    .mapNotNull { earlier -> function.matchWith(earlier) }
                    .maxByOrNull { it.similarity } ?: continue

            val percent = (match.similarity * PERCENT_SCALE).roundToInt()
            report(CodeSmell(issue, Entity.from(function.declaration), "${function.name} is $percent% similar to ${match.earlier.name}."))
        }
    }

    private fun directCalls(declaration: KtNamedFunction): Set<String> {
        val body = declaration.bodyExpression ?: return emptySet()
        return PsiTreeUtil.collectElementsOfType(body, KtCallExpression::class.java)
            .filter { PsiTreeUtil.getParentOfType(it, KtNamedFunction::class.java) == declaration }
            .mapNotNull { (it.calleeExpression as? KtNameReferenceExpression)?.getReferencedName() }
            .toSet()
    }

    private data class Match(val earlier: Function, val similarity: Double)

    private data class Function(val declaration: KtNamedFunction, val name: String, val calls: Set<String>) {
        fun matchWith(earlier: Function): Match? {
            val callRelated = earlier.name in calls || name in earlier.calls
            val threshold = if (callRelated) CALL_THRESHOLD else INDEPENDENT_THRESHOLD
            val similarity = contiguousSimilarity(name, earlier.name)
            return if (similarity > threshold) Match(earlier, similarity) else null
        }
    }

    private companion object {
        const val CALL_THRESHOLD = 0.50
        const val INDEPENDENT_THRESHOLD = 0.75
        const val PERCENT_SCALE = 100

        fun contiguousSimilarity(
            firstName: String,
            secondName: String,
        ): Double {
            val first = firstName.lowercase()
            val second = secondName.lowercase()
            val lengths = IntArray(second.length + 1)
            var longest = 0
            for (letter in first) {
                for (index in second.indices.reversed()) {
                    lengths[index + 1] = if (letter == second[index]) lengths[index] + 1 else 0
                    longest = maxOf(longest, lengths[index + 1])
                }
            }
            return longest.toDouble() / maxOf(first.length, second.length)
        }
    }
}
