package com.bakasoft.setupwizard.domain.usecases

import com.sonozaki.superuser.superuser.SuperUser
import java.lang.reflect.Proxy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class SetupMagiskAutomaticallyUseCaseTest {
    @Test
    fun appliesAllThreeStepsInOrder() = runBlocking {
        val calls = mutableListOf<Pair<String, List<Any?>>>()
        val backend = commandBackend { method, args -> calls += method to args }

        SetupMagiskAutomaticallyUseCase { backend }()

        assertEquals(
            listOf(
                "changeMagiskLogsStatus" to listOf(false),
                "changeMagiskNotificationsStatus" to listOf(false),
                "deleteMagiskLogs" to emptyList(),
            ),
            calls,
        )
    }

    @Test
    fun reportsFailureAfterAPreviousStepSucceeds() = runBlocking {
        val failure = IllegalStateException("Notifications setting failed")
        val calls = mutableListOf<String>()
        val backend = commandBackend { method, _ ->
            calls += method
            if (method == "changeMagiskNotificationsStatus") throw failure
        }

        val result = runCatching { SetupMagiskAutomaticallyUseCase { backend }() }

        assertSame(failure, result.exceptionOrNull())
        assertEquals(listOf("changeMagiskLogsStatus", "changeMagiskNotificationsStatus"), calls)
    }

    @Test
    fun propagatesCancellationBeforeTheRemainingSteps() = runBlocking {
        val cancellation = CancellationException("Cancelled")
        val calls = mutableListOf<String>()
        val backend = commandBackend { method, _ ->
            calls += method
            throw cancellation
        }

        val result = runCatching { SetupMagiskAutomaticallyUseCase { backend }() }

        assertSame(cancellation, result.exceptionOrNull())
        assertEquals(listOf("changeMagiskLogsStatus"), calls)
    }

    private fun commandBackend(onCall: (String, List<Any?>) -> Unit): SuperUser = Proxy.newProxyInstance(
        SuperUser::class.java.classLoader,
        arrayOf(SuperUser::class.java),
    ) { _, method, args ->
        // The JVM passes a continuation after the declared arguments of a suspend function.
        onCall(method.name, args.orEmpty().dropLast(1))
    } as SuperUser
}
