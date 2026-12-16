package com.example

import com.example.auth.AuthActionMode
import com.example.auth.AuthErrorKind
import com.example.auth.AuthFlowUiState
import com.example.auth.FirebaseAuthCoordinator
import com.example.model.GlobalLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FirebaseAuthCoordinatorTest {

    @Test
    fun classifyAuthError_mapsNoCredentialToActionableRecovery() {
        val state = FirebaseAuthCoordinator.classifyAuthError(
            exception = androidx.credentials.exceptions.NoCredentialException("No saved credentials"),
            mode = AuthActionMode.CREATE_ACCOUNT,
            language = GlobalLanguage.ARABIC
        )

        assertEquals(AuthErrorKind.NO_CREDENTIAL, state.kind)
        assertEquals(AuthActionMode.CREATE_ACCOUNT, state.mode)
        assertTrue(state.canAddDeviceAccount)
        assertTrue(state.message.contains("Google"))
    }

    @Test
    fun classifyAuthError_mapsNetworkFailureForSignIn() {
        val state = FirebaseAuthCoordinator.classifyAuthError(
            exception = IllegalStateException("Network timeout while reaching Firebase"),
            mode = AuthActionMode.SIGN_IN,
            language = GlobalLanguage.ENGLISH
        )

        assertEquals(AuthErrorKind.NETWORK, state.kind)
        assertEquals(AuthActionMode.SIGN_IN, state.mode)
        assertFalse(state.canAddDeviceAccount)
        assertTrue(state.message.contains("internet", ignoreCase = true))
    }

    @Test
    fun classifyAuthError_preservesUnknownErrorDetailsCleanly() {
        val state = FirebaseAuthCoordinator.classifyAuthError(
            exception = IllegalArgumentException("Unexpected token signature"),
            mode = AuthActionMode.SIGN_IN,
            language = GlobalLanguage.ENGLISH
        )

        assertEquals(AuthErrorKind.UNKNOWN, state.kind)
        assertEquals("Unexpected token signature", state.message)
    }

    @Test
    fun successState_distinguishesNewAccountAndSignInModes() {
        val created = AuthFlowUiState.Success(
            uid = "uid_new_123",
            displayName = "Hamza",
            email = "hamza@example.com",
            isNewUser = true,
            mode = AuthActionMode.CREATE_ACCOUNT
        )
        val signedIn = AuthFlowUiState.Success(
            uid = "uid_old_456",
            displayName = "Sara",
            email = "sara@example.com",
            isNewUser = false,
            mode = AuthActionMode.SIGN_IN
        )

        assertTrue(created.isNewUser)
        assertEquals(AuthActionMode.CREATE_ACCOUNT, created.mode)
        assertFalse(signedIn.isNewUser)
        assertEquals(AuthActionMode.SIGN_IN, signedIn.mode)
    }
}
