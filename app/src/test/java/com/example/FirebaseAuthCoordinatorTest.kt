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

    @Test
    fun validateSignUpInputs_rejectsMissingOrInvalidFields() {
        val emptyName = FirebaseAuthCoordinator.validateSignUpInputs(
            fullName = " ",
            email = "user@example.com",
            password = "password123",
            confirmPassword = "password123",
            language = GlobalLanguage.ARABIC
        )
        assertEquals(AuthErrorKind.VALIDATION, emptyName?.kind)

        val badEmail = FirebaseAuthCoordinator.validateSignUpInputs(
            fullName = "Hamza",
            email = "invalid-email",
            password = "password123",
            confirmPassword = "password123",
            language = GlobalLanguage.ENGLISH
        )
        assertEquals(AuthErrorKind.VALIDATION, badEmail?.kind)

        val shortPass = FirebaseAuthCoordinator.validateSignUpInputs(
            fullName = "Hamza",
            email = "hamza@example.com",
            password = "123",
            confirmPassword = "123",
            language = GlobalLanguage.ENGLISH
        )
        assertEquals(AuthErrorKind.VALIDATION, shortPass?.kind)

        val mismatch = FirebaseAuthCoordinator.validateSignUpInputs(
            fullName = "Hamza",
            email = "hamza@example.com",
            password = "password123",
            confirmPassword = "password456",
            language = GlobalLanguage.ARABIC
        )
        assertEquals(AuthErrorKind.VALIDATION, mismatch?.kind)

        val valid = FirebaseAuthCoordinator.validateSignUpInputs(
            fullName = "Hamza",
            email = "hamza@example.com",
            password = "password123",
            confirmPassword = "password123",
            language = GlobalLanguage.ARABIC
        )
        assertEquals(null, valid)
    }

    @Test
    fun classifyAuthError_mapsDisabledProviderCleanly() {
        val state = FirebaseAuthCoordinator.classifyAuthError(
            exception = IllegalStateException("ERROR_OPERATION_NOT_ALLOWED: sign-in provider is disabled"),
            mode = AuthActionMode.CREATE_ACCOUNT,
            language = GlobalLanguage.ARABIC
        )

        assertEquals(AuthErrorKind.PROVIDER_DISABLED, state.kind)
        assertTrue(state.message.contains("Google"))
    }

    @Test
    fun sessionTokenManager_persistsTokenSwitchesAccountAndClearsOnSignOut() = kotlinx.coroutines.test.runTest {
        val manager = com.example.auth.SessionTokenManager(com.example.auth.InMemorySessionTokenStore())

        // Initially no active session
        assertEquals(null, manager.readSession())

        // Save Account A session token
        manager.saveSession(
            uid = "uid_alpha",
            email = "alpha@madar.app",
            displayName = "Alpha User",
            authToken = "jwt_token_alpha_123"
        )
        val savedA = manager.readSession()
        assertTrue(savedA?.isActive == true)
        assertEquals("uid_alpha", savedA?.uid)
        assertEquals("jwt_token_alpha_123", savedA?.authToken)

        // Sign out clears stored token completely
        manager.clearSession()
        assertEquals(null, manager.readSession())

        // Re-authenticate with Account B (account switch)
        manager.saveSession(
            uid = "uid_beta",
            email = "beta@madar.app",
            displayName = "Beta User",
            authToken = "jwt_token_beta_456"
        )
        val savedB = manager.readSession()
        assertTrue(savedB?.isActive == true)
        assertEquals("uid_beta", savedB?.uid)
        assertEquals("jwt_token_beta_456", savedB?.authToken)
    }

    @Test
    fun classifyAuthError_mapsUnsupportedCredentialProviderToConfiguration() {
        val state = FirebaseAuthCoordinator.classifyAuthError(
            exception = androidx.credentials.exceptions.GetCredentialUnsupportedException("Credential manager unsupported"),
            mode = AuthActionMode.SIGN_IN,
            language = GlobalLanguage.ARABIC
        )

        assertEquals(AuthErrorKind.CONFIGURATION, state.kind)
        assertEquals(AuthActionMode.SIGN_IN, state.mode)
        assertTrue(state.message.contains("Google"))
    }

    @Test
    fun mapLocalizedErrorMessage_handlesFirebaseAuthCredentialAndRateLimitCodes() {
        val invalidCredAr = FirebaseAuthCoordinator.mapLocalizedErrorMessage(
            kind = AuthErrorKind.FIREBASE_AUTH,
            rawMessage = "ERROR_INVALID_CREDENTIAL",
            language = GlobalLanguage.ARABIC
        )
        assertTrue(invalidCredAr.contains("غير صحيحة"))

        val tooManyEn = FirebaseAuthCoordinator.mapLocalizedErrorMessage(
            kind = AuthErrorKind.FIREBASE_AUTH,
            rawMessage = "ERROR_TOO_MANY_REQUESTS",
            language = GlobalLanguage.ENGLISH
        )
        assertTrue(tooManyEn.contains("Too many", ignoreCase = true))
    }
}
