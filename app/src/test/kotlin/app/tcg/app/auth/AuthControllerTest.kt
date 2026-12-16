package app.tcg.app.auth

import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AuthControllerTest {

    private class FakeRemote : AuthRemote {
        var signInResult: AuthSession? = null
        var signInError: AuthError? = null
        var signUpResult: RemoteAuth? = null
        var signUpError: AuthError? = null
        var refreshResult: AuthSession? = null
        var refreshError: AuthError? = null
        var signOutThrows = false
        var deleteError: AuthError? = null
        val deleteErrors = ArrayDeque<AuthError>()
        val deleteAttemptTokens = mutableListOf<String>()
        val signedOutTokens = mutableListOf<String>()
        val deletedTokens = mutableListOf<String>()
        var refreshCalls = 0
        var refreshGate: CompletableDeferred<Unit>? = null

        override suspend fun signUp(email: String, password: String): RemoteAuth {
            signUpError?.let { throw AuthRemoteException(it, "signup failed") }
            return checkNotNull(signUpResult)
        }

        override suspend fun signIn(email: String, password: String): AuthSession {
            signInError?.let { throw AuthRemoteException(it, "signin failed") }
            return checkNotNull(signInResult)
        }

        override suspend fun refresh(refreshToken: String): AuthSession {
            refreshCalls += 1
            refreshGate?.await()
            refreshError?.let { throw AuthRemoteException(it, "refresh failed") }
            return checkNotNull(refreshResult)
        }

        override suspend fun signOut(accessToken: String) {
            if (signOutThrows) throw AuthRemoteException(AuthError.Network, "offline")
            signedOutTokens += accessToken
        }

        override suspend fun deleteAccount(accessToken: String) {
            deleteAttemptTokens += accessToken
            val queued = if (deleteErrors.isNotEmpty()) deleteErrors.removeFirst() else deleteError
            queued?.let { throw AuthRemoteException(it, "delete failed") }
            deletedTokens += accessToken
        }
    }

    private class FakeStore : SessionStore {
        var session: AuthSession? = null
        var writes = 0
        var clears = 0

        override suspend fun read(): AuthSession? = session
        override suspend fun write(session: AuthSession) {
            writes += 1
            this.session = session
        }

        override suspend fun clear() {
            clears += 1
            session = null
        }
    }

    private lateinit var remote: FakeRemote
    private lateinit var store: FakeStore
    private var nowEpochSeconds = 1_000L

    private fun session(
        token: String = "access-1",
        refresh: String = "refresh-1",
        expiresAt: Long = 2_000L,
        userId: String = "user-1",
        email: String = "a@example.com",
    ) = AuthSession(userId, email, token, refresh, expiresAt)

    private fun controller() = AuthController(remote, store) { nowEpochSeconds }

    @Before
    fun setUp() {
        remote = FakeRemote()
        store = FakeStore()
    }

    @Test
    fun `start is signed out when no session is stored`() = runTest {
        val controller = controller()
        controller.start()
        assertEquals(AuthState.SignedOut, controller.state.value)
    }

    @Test
    fun `start restores a stored unexpired session without a network call`() = runTest {
        store.session = session(expiresAt = 2_000L)
        val controller = controller()
        controller.start()
        assertEquals(AuthState.SignedIn(session()), controller.state.value)
        assertEquals(0, remote.refreshCalls)
    }

    @Test
    fun `sign up with auto-confirm signs in and persists the session`() = runTest {
        remote.signUpResult = RemoteAuth.Session(session())
        val controller = controller()
        val result = controller.signUp("a@example.com", "pw")
        assertTrue(result is AuthResult.Success)
        assertEquals(AuthState.SignedIn(session()), controller.state.value)
        assertEquals(session(), store.session)
    }

    @Test
    fun `sign up awaiting verification does not persist a session`() = runTest {
        remote.signUpResult = RemoteAuth.VerificationRequired("a@example.com")
        val controller = controller()
        val result = controller.signUp("a@example.com", "pw")
        assertTrue(result is AuthResult.Success)
        assertEquals(AuthState.AwaitingVerification("a@example.com"), controller.state.value)
        assertNull(store.session)
    }

    @Test
    fun `sign in signs in and persists the session`() = runTest {
        remote.signInResult = session()
        val controller = controller()
        val result = controller.signIn("a@example.com", "pw")
        assertTrue(result is AuthResult.Success)
        assertEquals(AuthState.SignedIn(session()), controller.state.value)
        assertEquals(session(), store.session)
    }

    @Test
    fun `invalid credentials surfaces a typed failure and stays signed out`() = runTest {
        remote.signInError = AuthError.InvalidCredentials
        val controller = controller()
        val result = controller.signIn("a@example.com", "wrong")
        assertEquals(AuthResult.Failure(AuthError.InvalidCredentials), result)
        assertEquals(AuthState.SignedOut, controller.state.value)
        assertNull(store.session)
    }

    @Test
    fun `start refreshes an expired stored session`() = runTest {
        store.session = session(token = "old", refresh = "refresh-1", expiresAt = 500L)
        nowEpochSeconds = 1_000L
        val refreshed = session(token = "new", refresh = "refresh-2", expiresAt = 3_000L)
        remote.refreshResult = refreshed
        val controller = controller()
        controller.start()
        assertEquals(AuthState.SignedIn(refreshed), controller.state.value)
        assertEquals(refreshed, store.session)
        assertEquals(1, remote.refreshCalls)
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test
    fun `late startup refresh does not replace a newer signed in account`() = runTest {
        store.session = session(expiresAt = 500L)
        remote.refreshResult = session(token = "refreshed")
        remote.refreshGate = CompletableDeferred()
        remote.signInResult = session(token = "new-account", userId = "user-2")
        val controller = controller()
        val startup = launch { controller.start() }
        runCurrent()
        controller.signIn("new@example.com", "pw")
        remote.refreshGate?.complete(Unit)
        startup.join()
        assertEquals(remote.signInResult, store.session)
        assertEquals(AuthState.SignedIn(remote.signInResult!!), controller.state.value)
    }

    @Test
    fun `network failure during startup keeps the stored session and reports offline`() = runTest {
        val stored = session(expiresAt = 500L)
        store.session = stored
        nowEpochSeconds = 1_000L
        remote.refreshError = AuthError.Network
        val controller = controller()
        controller.start()
        assertEquals(stored, store.session)
        assertEquals(0, store.clears)
        assertEquals(AuthState.SignedIn(stored, offline = true), controller.state.value)
    }

    @Test
    fun `start clears the session when the refresh is rejected`() = runTest {
        store.session = session(expiresAt = 500L)
        nowEpochSeconds = 1_000L
        remote.refreshError = AuthError.InvalidCredentials
        val controller = controller()
        controller.start()
        assertEquals(AuthState.SignedOut, controller.state.value)
        assertEquals(1, store.clears)
        assertNull(store.session)
    }

    @Test
    fun `refresh replaces the stored session after a rejected token`() = runTest {
        store.session = session(token = "old", expiresAt = 500L)
        val refreshed = session(token = "new", refresh = "refresh-2", expiresAt = 3_000L)
        remote.refreshResult = refreshed
        val controller = controller()

        assertEquals(SessionRefresh.Refreshed(refreshed), controller.refreshSession())
        assertEquals(refreshed, store.session)
        assertEquals(AuthState.SignedIn(refreshed), controller.state.value)
    }

    @Test
    fun `refresh keeps the session when the server is unreachable`() = runTest {
        store.session = session(expiresAt = 500L)
        remote.refreshError = AuthError.Network
        val controller = controller()

        assertEquals(SessionRefresh.Unavailable, controller.refreshSession())
        assertEquals(session(expiresAt = 500L), store.session)
        assertEquals(0, store.clears)
    }

    @Test
    fun `refresh signs out when the server rejects the credential`() = runTest {
        store.session = session(expiresAt = 500L)
        remote.refreshError = AuthError.InvalidCredentials
        val controller = controller()

        assertEquals(SessionRefresh.Rejected, controller.refreshSession())
        assertEquals(AuthState.SignedOut, controller.state.value)
        assertNull(store.session)
        assertEquals(1, store.clears)
    }

    @Test
    fun `sign out clears the session, calls remote logout, and never touches the collection`() = runTest {
        remote.signInResult = session()
        val controller = controller()
        controller.signIn("a@example.com", "pw")

        controller.signOut()

        assertEquals(AuthState.SignedOut, controller.state.value)
        assertEquals(listOf("access-1"), remote.signedOutTokens)
        assertNull(store.session)
        assertEquals(1, store.clears)
    }

    @Test
    fun `delete account clears the session, calls the remote, and signs out`() = runTest {
        remote.signInResult = session()
        val controller = controller()
        controller.signIn("a@example.com", "pw")

        val result = controller.deleteAccount()

        assertEquals(AuthResult.Success(AuthState.SignedOut), result)
        assertEquals(listOf("access-1"), remote.deletedTokens)
        assertEquals(AuthState.SignedOut, controller.state.value)
        assertNull(store.session)
        assertEquals(1, store.clears)
    }

    @Test
    fun `delete account keeps the session when the server is unreachable`() = runTest {
        remote.signInResult = session()
        remote.deleteError = AuthError.Network
        val controller = controller()
        controller.signIn("a@example.com", "pw")

        val result = controller.deleteAccount()

        assertTrue(result is AuthResult.Failure)
        assertEquals(AuthError.Network, (result as AuthResult.Failure).error)
        assertTrue(controller.state.value is AuthState.SignedIn)
        assertEquals("access-1", store.session?.accessToken)
        assertTrue(remote.deletedTokens.isEmpty())
    }

    @Test
    fun `delete account refreshes a rejected token once and retries with the new token`() = runTest {
        remote.signInResult = session("old-access", "refresh-1")
        remote.deleteErrors.add(AuthError.InvalidCredentials)
        remote.refreshResult = session("new-access", "refresh-2")
        val controller = controller()
        controller.signIn("a@example.com", "pw")

        val result = controller.deleteAccount()

        assertEquals(AuthResult.Success(AuthState.SignedOut), result)
        assertEquals(listOf("old-access", "new-access"), remote.deleteAttemptTokens)
        assertEquals(listOf("new-access"), remote.deletedTokens)
        assertEquals(1, remote.refreshCalls)
        assertEquals(AuthState.SignedOut, controller.state.value)
        assertNull(store.session)
        assertEquals(1, store.clears)
    }

    @Test
    fun `sign out is safe when remote logout fails`() = runTest {
        remote.signInResult = session()
        remote.signOutThrows = true
        val controller = controller()
        controller.signIn("a@example.com", "pw")

        controller.signOut()

        assertEquals(AuthState.SignedOut, controller.state.value)
        assertNull(store.session)
        assertEquals(1, store.clears)
    }
}
