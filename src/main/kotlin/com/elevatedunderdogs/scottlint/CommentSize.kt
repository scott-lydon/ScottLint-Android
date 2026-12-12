package com.elevatedunderdogs.scottlint

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.com.intellij.psi.PsiComment
import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtFile

internal class CommentSize(config: Config) : Rule(config) {
    override val issue = Issue(javaClass.simpleName, Severity.Style, "Keep comments short.", Debt.FIVE_MINS)

    override fun visitKtFile(file: KtFile) {
        val document = file.viewProvider.document ?: return
        val source = file.text
        val comments = PsiTreeUtil.findChildrenOfType(file, PsiComment::class.java).sortedBy { it.textOffset }
        var previous: PsiComment? = null
        var groupSize = 0

        for (comment in comments) {
            val start = document.getLineNumber(comment.textOffset)
            val end = document.getLineNumber(comment.textRange.endOffset - 1)
            val continued = previous?.let { continuesLineComment(it, comment, source) } == true
            groupSize = if (continued) groupSize + 1 else end - start + 1

            if (groupSize == MAX_LINES + 1 || !continued && groupSize > MAX_LINES) {
                report(CodeSmell(issue, Entity.from(comment), "Comments may span at most $MAX_LINES lines."))
            }
            if ((start..end).any { document.getLineEndOffset(it) - document.getLineStartOffset(it) > MAX_COLUMNS }) {
                report(CodeSmell(issue, Entity.from(comment), "Lines containing comments may have at most $MAX_COLUMNS characters."))
            }
            previous = comment
        }
    }

    private fun continuesLineComment(
        previous: PsiComment,
        current: PsiComment,
        source: String,
    ): Boolean {
        if (previous.tokenType != KtTokens.EOL_COMMENT || current.tokenType != KtTokens.EOL_COMMENT) return false
        val gap = source.substring(previous.textRange.endOffset, current.textOffset)
        return gap.count { it == '\n' } == 1 && gap.all(Char::isWhitespace)
    }

    private companion object {
        const val MAX_LINES = 2
        const val MAX_COLUMNS = 100
    }
}
