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
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtEnumEntry
import org.jetbrains.kotlin.psi.KtSuperTypeListEntry
import org.jetbrains.kotlin.psi.KtUserType

internal class ModelName(config: Config) : Rule(config) {
    override val issue =
        Issue(javaClass.simpleName, Severity.Style, "Give model types a Model suffix.", Debt.TEN_MINS)

    private val exemptSupertypes: List<String> by config(
        listOf(
            "Activity", "Application", "ContentProvider", "Exception", "FileProvider", "Fragment", "Observer",
            "Parcelable", "Serializable", "Service", "View", "Worker",
        ),
    )

    override fun visitClass(klass: KtClass) {
        super.visitClass(klass)
        val name = klass.name ?: return
        if (klass.isInterface() || klass.isEnum() || klass.isAnnotation()) return
        if (klass.isSealed() || klass.isClosedVariant()) return
        if (klass.extendsAndroidReceiver()) return
        if (name.endsWith("Model", ignoreCase = true) || klass.superTypeListEntries.isEmpty()) return
        if (klass.superTypeListEntries.any { entry -> exemptSupertypes.any { entry.simpleTypeName().endsWith(it) } }) return
        report(CodeSmell(issue, Entity.from(klass), "A derived model type should use the Model suffix."))
    }
}

internal fun KtSuperTypeListEntry.simpleTypeName(): String = (typeReference?.typeElement as? KtUserType)?.referencedName.orEmpty()

internal fun KtClass.isClosedVariant(): Boolean {
    if (this is KtEnumEntry) return true
    val parent = PsiTreeUtil.getParentOfType(this, KtClass::class.java) ?: return false
    return parent.isSealed() && superTypeListEntries.any { it.simpleTypeName() == parent.name }
}

internal fun KtClass.extendsAndroidReceiver(): Boolean {
    val frameworkType = "android.content.BroadcastReceiver"
    val importedNames =
        containingKtFile.importDirectives
            .filter { it.importedFqName?.asString() == frameworkType }
            .map { it.aliasName ?: "BroadcastReceiver" }
    return superTypeListEntries.any { entry ->
        entry.typeReference?.text == frameworkType || entry.typeReference?.text in importedNames
    }
}
