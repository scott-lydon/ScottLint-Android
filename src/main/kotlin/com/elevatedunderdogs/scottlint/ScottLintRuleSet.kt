package com.elevatedunderdogs.scottlint

import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.RuleSet
import io.gitlab.arturbosch.detekt.api.RuleSetProvider

class ScottLintRuleSet : RuleSetProvider {
    override val ruleSetId = "scottlint"

    override fun instance(config: Config): RuleSet =
        RuleSet(
            ruleSetId,
            listOf(
                CommentSize(config),
                ComputedProperty(config),
                DeclarationNames(config),
                FileLength(config),
                FileLengthWarning(config),
                ModelName(config),
                MutableSingleton(config),
                OneTypePerFile(config),
                PrivateConstructors(config),
                ReceiverExtension(config),
                RecursiveNames(config),
                ShallowCallStack(config),
                SharedWebContracts(config),
                SingleInterfaceMember(config),
                StoredProperties(config),
            ),
        )
}
