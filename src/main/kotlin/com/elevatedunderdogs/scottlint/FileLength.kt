package com.elevatedunderdogs.scottlint

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import io.gitlab.arturbosch.detekt.api.config
import org.jetbrains.kotlin.psi.KtCallableDeclaration
import org.jetbrains.kotlin.psi.KtFile

private const val DEFAULT_FILE_LIMIT = 200
private const val DEFAULT_FILE_WARNING = 150

internal class FileLength(config: Config) : FileLengthRule(config, DEFAULT_FILE_LIMIT)

internal class FileLengthWarning(config: Config) : FileLengthRule(config, DEFAULT_FILE_WARNING)

internal abstract class FileLengthRule(config: Config, defaultMaxLines: Int) : Rule(config) {
    override val issue =
        Issue(javaClass.simpleName, Severity.Maintainability, "Keep source files focused.", Debt.TWENTY_MINS)

    private val maxLines: Int by config(defaultMaxLines)
    private val excludeTopLevelExtensions: Boolean by config(true)

    override fun visitKtFile(file: KtFile) {
        val document = file.viewProvider.document ?: return
        val source = file.text
        val extensions =
            file.declarations.filterIsInstance<KtCallableDeclaration>()
                .filter { excludeTopLevelExtensions && it.receiverTypeReference != null }
        val excluded =
            extensions.flatMap { declaration ->
                val range = declaration.textRange
                val first = document.getLineNumber(range.startOffset)
                val last = document.getLineNumber(range.endOffset - 1)
                (first..last).filter { line ->
                    val start = document.getLineStartOffset(line)
                    val end = document.getLineEndOffset(line)
                    source.substring(start, range.startOffset.coerceIn(start, end)).isBlank() &&
                        source.substring(range.endOffset.coerceIn(start, end), end).isBlank()
                }
            }.toSet()
        val finalNewline = if (source.endsWith('\n')) 1 else 0
        val lines = document.lineCount - excluded.size - finalNewline
        if (lines > maxLines) {
            report(CodeSmell(issue, Entity.from(file), "File has $lines lines. Maximum is $maxLines."))
        }
    }
}
