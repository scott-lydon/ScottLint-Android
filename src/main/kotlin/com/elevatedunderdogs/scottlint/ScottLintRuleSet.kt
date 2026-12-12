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
                DeclarationNames(config),
                PrivateConstructors(config),
                RecursiveNames(config),
                SharedWebContracts(config),
            ),
        )
}
