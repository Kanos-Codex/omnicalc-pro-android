package com.example.data

import com.example.base.FirestoreEmulatorTestBase
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class CalculatorRepositoryRuleTest : FirestoreEmulatorTestBase() {

    @Test
    fun addCalculation_validPayload_createsDocumentAndReturnsId() = runBlocking {
        signInTestUser(ALICE_EMAIL)
        val repository = CalculatorRepository(firestore)

        val createResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.addCalculation(
                expression = "sin(30) * 100",
                result = "50",
                category = "scientific",
                isFavorite = true
            )
        }
        assertTrue(createResult.isSuccess)
        val calcId = createResult.getOrThrow()
        assertTrue(calcId.isNotEmpty())
    }

    @Test
    fun getUserCalculations_authenticatedOwner_returnsMatchingRecords() = runBlocking {
        signInTestUser(ALICE_EMAIL)
        val repository = CalculatorRepository(firestore)
        val calcId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.addCalculation("25 * 4", "100", "standard").getOrThrow()
        }

        val listResult = withTimeout(DEFAULT_TIMEOUT_MS) { repository.getUserCalculations() }
        assertTrue(listResult.isSuccess)
        assertTrue(listResult.getOrThrow().map { it.id }.contains(calcId))
    }

    @Test
    fun observeCalculations_authenticatedOwner_emitsRealtimeUpdates() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val repository = CalculatorRepository(firestore)
        val calcId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.addCalculation("10 km to mi", "6.21371 mi", "conversion").getOrThrow()
        }

        val emitted = withTimeout(FLOW_TIMEOUT_MS) {
            repository.observeCalculations(aliceUid).first { list -> list.any { it.id == calcId } }
        }
        assertTrue(emitted.map { it.id }.contains(calcId))
    }

    @Test
    fun getCalculationForOwner_crossUserAccess_failsWithPermissionDenied() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val aliceRepo = CalculatorRepository(firestore)
        val calcId = withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.addCalculation("99 + 1", "100", "standard").getOrThrow()
        }

        signInTestUser(BOB_EMAIL)
        val bobRepo = CalculatorRepository(firestore)
        val result = withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.getCalculationForOwner(aliceUid, calcId)
        }
        assertTrue(result.isFailure)
        val exception = result.exceptionOrNull() as? FirebaseFirestoreException
        assertNotNull(exception)
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, exception?.code)
    }

    @Test
    fun observeCalculations_unauthenticatedUser_failsWithPermissionDenied() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        auth.signOut()
        val repository = CalculatorRepository(firestore)

        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                repository.observeCalculations(aliceUid).first()
            }
            fail("Expected exception for unauthenticated user")
        } catch (e: Exception) {
            val firestoreException = checkNotNull(e.unwrapFirestoreException()) {
                "Expected nested FirebaseFirestoreException, got $e"
            }
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, firestoreException.code)
        }
    }

    private companion object {
        const val ALICE_EMAIL = "alice@omnicalc.test"
        const val BOB_EMAIL = "bob@omnicalc.test"
        const val DEFAULT_TIMEOUT_MS = 5000L
        const val FLOW_TIMEOUT_MS = 3000L
    }
}
