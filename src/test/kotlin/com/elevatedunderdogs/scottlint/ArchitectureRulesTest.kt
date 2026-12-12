package com.elevatedunderdogs.scottlint

import io.gitlab.arturbosch.detekt.test.TestConfig
import io.gitlab.arturbosch.detekt.test.lint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArchitectureRulesTest {
    @Test
    fun proposesPropertyForExplicitValuesAndPreservesKotlinMethodContracts() {
        val source =
            """
            class Session {
                fun token(): String = "token"
                suspend fun refresh(): String = "token"
                override fun toString(): String = "session"
                operator fun invoke(): String = "session"
                fun <T> empty(): List<T> = emptyList()
                fun touch(): Unit {}
                @Composable fun render(): String = ""
            }
            """.trimIndent()
        val findings = ComputedProperty(TestConfig()).lint(source)
        assertEquals(1, findings.size)
        assertTrue(findings.single().message.contains("token"))
    }

    @Test
    fun countsPhysicalLinesAndExemptsStandaloneExtensions() {
        val source =
            """
            val base = 1
            fun Int.longExtension(): Int {
                val result = this
                return result
            }
            """.trimIndent() + "\n"
        assertTrue(FileLength(TestConfig("maxLines" to 1)).lint(source).isEmpty())
        val config = TestConfig("maxLines" to 1, "excludeTopLevelExtensions" to false)
        assertEquals(1, FileLength(config).lint(source).size)
        val sharedLine = "class Sample; fun Int.increment() = this + 1"
        assertEquals(1, FileLength(TestConfig("maxLines" to 0)).lint(sharedLine).size)
    }

    @Test
    fun checksDerivedModelNamesAndAllowsAndroidFrameworkTypes() {
        val source =
            """
            class Session : SessionContract
            class SessionModel : SessionContract
            class MainScreen : android.app.Activity()
            class ReferralImageSource : androidx.core.content.FileProvider()
            class SettingsSource : android.content.ContentProvider()
            class RemoteSource : DataProvider()
            class Catalog
            sealed class Result { data class Empty(val code: Int) : Result() }
            """.trimIndent()
        assertEquals(2, ModelName(TestConfig()).lint(source).size)
    }

    @Test
    fun recognizesAndroidReceiversWithoutExemptingApplicationModels() {
        val source =
            """
            import android.content.BroadcastReceiver as PlatformReceiver

            class DeclineReceiver : PlatformReceiver()
            class ReminderReceiver : android.content.BroadcastReceiver()
            class RemoteSource : example.BroadcastReceiver()
            """.trimIndent()
        assertEquals(1, ModelName(TestConfig()).lint(source).size)
        assertEquals(1, StoredProperties(TestConfig()).lint(source).size)
    }

    @Test
    fun flagsUnrelatedTypesAndAllowsInterfaceComposition() {
        assertEquals(1, OneTypePerFile(TestConfig()).lint("class Primary; class Secondary").size)
        val interfaces =
            """
            interface Reader
            interface Writer
            interface ReadWrite : Reader, Writer
            """.trimIndent()
        assertTrue(OneTypePerFile(TestConfig()).lint(interfaces).isEmpty())
        assertTrue(OneTypePerFile(TestConfig()).lint("class Screen { class Nested }; typealias Alias = Screen").isEmpty())
    }

    @Test
    fun recognizesExtensionCandidatesWithoutSuggestingMixedReceiverOperations() {
        val source =
            """
            fun display(user: User) = user.first + user.last
            fun displayOther(user: User) = user.first + user.last + suffix
            fun User.label() = this.first + this.last
            fun active(user: User) = user.active
            fun localLabel(): String {
                val user = loadUser()
                return user.first + user.last
            }
            """.trimIndent()
        assertEquals(2, ReceiverExtension(TestConfig()).lint(source).size)
    }

    @Test
    fun findsDeepChainsAndIgnoresCyclesAndForeignReceivers() {
        val source =
            """
            class ScreenViewModel {
                fun start() = validate()
                fun validate() = decode("item") { }
                fun decode(input: String, done: () -> Unit) = this.persist()
                fun persist() = complete()
                fun complete() = Unit
                fun cycleA(): Unit = cycleB()
                fun cycleB(): Unit = cycleA()
                fun foreign() = other.start()
            }
            """.trimIndent()
        val findings = ShallowCallStack(TestConfig()).lint(source)
        assertEquals(1, findings.size)
        assertTrue(findings.single().message.contains("start -> validate -> decode -> persist -> complete"))
    }

    @Test
    fun countsInterfaceMembersDeclaredInThatInterface() {
        val source =
            """
            interface Parent { val id: Long }
            interface Reader : Parent { fun read(): String }
            interface Repository { fun read(): String; fun write(value: String) }
            """.trimIndent()
        assertEquals(1, SingleInterfaceMember(TestConfig()).lint(source).size)
    }

    @Test
    fun countsConstructorAndBackingPropertiesButNotComputedPropertiesOrLocals() {
        val source =
            """
            class Meeting(val name: String, val time: Long)
            class Form(val name: String) {
                val fullName get() = name
                fun edit() { val value = name }
            }
            class Editor(val name: String) { val value by lazy { name } }
            class ReferralImageSource : androidx.core.content.FileProvider()
            class SettingsSource : android.content.ContentProvider()
            class RemoteSource : DataProvider()
            @JvmInline value class MeetingId(val value: String)
            enum class Status { LIVE, DONE }
            sealed class Result { data class Error(val message: String) : Result() }
            """.trimIndent()
        assertEquals(2, StoredProperties(TestConfig()).lint(source).size)
    }

    @Test
    fun detectsNamedObjectsAndCompanionsWithMutableState() {
        val source =
            """
            object Settings { var active = true }
            object Constants { const val width = 10 }
            class Cache { companion object { var cached = 0 } }
            val local = object { var value = 0 }
            """.trimIndent()
        assertEquals(2, MutableSingleton(TestConfig()).lint(source).size)
    }

    @Test
    fun recognizesForbiddenVariableAndRoleNames() {
        val source =
            """
            interface ListAdapter
            class ObjectFactory
            class WelcomeCoordinator
            interface ClientProtocol
            val forbidden = ""
            val buildAccount = 0
            val permission = true
            """.trimIndent()
        assertEquals(6, DeclarationNames(TestConfig()).lint(source).size)
    }
}
