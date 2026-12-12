package com.elevatedunderdogs.scottlint

import io.gitlab.arturbosch.detekt.test.TestConfig
import io.gitlab.arturbosch.detekt.test.lint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesTest {
    @Test
    fun acceptsTwoConsecutiveLinesAndIgnoresCommentMarkersInStrings() {
        val source =
            """
            // First
            // Second
            val url = "https://example.com"
            /** Short KDoc. */
            fun example() = Unit
            """.trimIndent()
        assertTrue(CommentSize(TestConfig()).lint(source).isEmpty())
    }

    @Test
    fun flagsConsecutiveLineCommentsAndMultilineKDoc() {
        val source =
            """
            // First
            // Second
            // Third
            /** First
             * Second
             */
            fun example() = Unit
            """.trimIndent()
        assertEquals(2, CommentSize(TestConfig()).lint(source).size)
    }

    @Test
    fun flagsInlineCommentWhenThePhysicalLineExceeds100Columns() {
        val comment = "val count = 0 // "
        val maxLine = comment.padEnd(100, 'x')
        assertTrue(CommentSize(TestConfig()).lint(maxLine).isEmpty())
        assertEquals(1, CommentSize(TestConfig()).lint(maxLine + "x").size)
    }

    @Test
    fun flagsClassesWithOnlyPrivateConstructors() {
        val source =
            """
            class SharedStore private constructor()
            class OrdinaryStore
            enum class Phase { STARTED, FINISHED }
            """.trimIndent()
        assertEquals(1, PrivateConstructors(TestConfig()).lint(source).size)
    }

    @Test
    fun checksOnlyFirstPartyEndpointPaths() {
        val source =
            """
            val endpoint = "https://akin.example/login"
            val base = "https://akin.example/"
            val icon = "https://akin.example/icon.png"
            val thirdParty = "https://auth.example/login"
            """.trimIndent()
        val config = TestConfig("ownedHosts" to listOf("akin.example"), "allowedPaths" to listOf("/icon.png"))
        val result = SharedWebContracts(config).lint(source)
        assertEquals(1, result.size)
        assertTrue(result.single().message.contains("/login"))
    }

    @Test
    fun usesLowerNameThresholdWhenOneFunctionCallsTheOther() {
        val source =
            """
            fun syncGreet() = syncGreetRecord()
            fun syncGreetRecord() = Unit
            fun syncConfig() = Unit
            """.trimIndent()
        val result = RecursiveNames(TestConfig()).lint(source)
        assertEquals(1, result.size)
        assertTrue(result.single().message.contains("syncGreetRecord"))
    }
}
