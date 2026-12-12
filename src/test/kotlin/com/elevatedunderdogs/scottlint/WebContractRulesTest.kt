package com.elevatedunderdogs.scottlint

import io.gitlab.arturbosch.detekt.test.TestConfig
import io.gitlab.arturbosch.detekt.test.lint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WebContractRulesTest {
    @Test
    fun resolvesLocalAliasesTemplatesAndUrlBuildersWhileRespectingShadowing() {
        val source =
            """
            val base = "https://akin.example/"
            val alias = base
            val concatenated = alias + "login"
            val interpolated = "${'$'}{alias}register"
            val built = alias.toHttpUrl().newBuilder().addPathSegment("verify").build()
            val ping = alias + "infra/health"
            fun external() {
                val alias = "https://external.example/"
                val ok = alias + "login"
            }
            """.trimIndent()
        val config = TestConfig("ownedHosts" to listOf("akin.example"), "allowedPaths" to listOf("/infra"))
        val paths = SharedWebContracts(config).lint(source).map { it.message.substringAfterLast("path ") }
        assertEquals(setOf("'/login'.", "'/register'.", "'/verify'."), paths.toSet())
        assertEquals(3, paths.size)
    }

    @Test
    fun honorsConfiguredEnvironmentAndLeavesUnknownHostsAlone() {
        val source =
            """
            val base = environment.baseUrl.trimEnd('/')
            val handWritten = base + "/register"
            val websocket = base + "/ws"
            val unrelated = thirdParty.baseUrl + "/register"
            """.trimIndent()
        val config =
            TestConfig(
                "ownedBaseExpressions" to listOf("environment.baseUrl"),
                "allowedPaths" to listOf("/ws"),
            )
        assertEquals(1, SharedWebContracts(config).lint(source).size)
    }

    @Test
    fun detectsFirstPartyKtorAndRetrofitContractsWhenEnabled() {
        val source =
            """
            import io.ktor.server.routing.get as endpoint
            import retrofit2.http.POST

            fun Route.routes() {
                endpoint("/signup") { }
                endpoint("/health") { }
            }

            interface AuthApi {
                @POST("/login")
                fun login()

                @POST("https://external.example/login")
                fun externalLogin()

                @POST("https://akin.example/reset")
                fun reset()
            }
            """.trimIndent()
        assertTrue(SharedWebContracts(TestConfig()).lint(source).isEmpty())
        val config =
            TestConfig(
                "checkKtorRoutes" to true,
                "checkRetrofitRoutes" to true,
                "ownedHosts" to listOf("akin.example"),
            )
        assertEquals(3, SharedWebContracts(config).lint(source).size)
    }
}
