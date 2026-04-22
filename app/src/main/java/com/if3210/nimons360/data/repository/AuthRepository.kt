package com.if3210.nimons360.data.repository

import com.if3210.nimons360.data.local.SecureTokenStore
import com.if3210.nimons360.data.remote.ApiService
import com.if3210.nimons360.model.LoginRequest
import com.if3210.nimons360.model.TokenData
import com.if3210.nimons360.util.Result
import com.if3210.nimons360.util.repositoryCall
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject
import retrofit2.HttpException

@Singleton
class AuthRepository @Inject constructor(
    private val apiService: ApiService,
    private val secureTokenStore: SecureTokenStore,
) {

    suspend fun login(email: String, password: String): Result<TokenData> {
        val inputValidationMessage = validateLoginInput(email, password)
        if (inputValidationMessage != null) {
            return Result.Error(inputValidationMessage)
        }

        val validatedEmail = email.trim()
        val validatedPassword = password
        return try {
            val response = apiService.login(
                LoginRequest(
                    email = validatedEmail,
                    password = validatedPassword,
                ),
            )
            secureTokenStore.saveToken(response.data.token)
            Result.Success(response.data)
        } catch (exception: HttpException) {
            Result.Error(
                message = mapLoginHttpError(exception),
                exception = exception,
            )
        } catch (exception: IOException) {
            Result.Error(
                message = NETWORK_ERROR_MESSAGE,
                exception = exception,
            )
        } catch (exception: Throwable) {
            Result.Error(
                message = FALLBACK_LOGIN_ERROR_MESSAGE,
                exception = exception,
            )
        }
    }

    suspend fun logout(): Result<Unit> {
        return repositoryCall {
            secureTokenStore.clearToken()
        }
    }

    fun tokenFlow(): Flow<String?> = secureTokenStore.tokenFlow()

    suspend fun getToken(): String? = secureTokenStore.getToken()

    private fun validateLoginInput(email: String, password: String): String? {
        val normalizedEmail = email.trim()
        if (normalizedEmail.isEmpty()) {
            return "Email must not be empty"
        }
        if (normalizedEmail.length > MAX_EMAIL_LENGTH) {
            return "Email is too long"
        }
        if (!EMAIL_PATTERN.matches(normalizedEmail)) {
            return "Email format is invalid"
        }

        if (password.isBlank()) {
            return "Password must not be empty"
        }
        if (password.length > MAX_PASSWORD_LENGTH) {
            return "Password is too long"
        }

        return null
    }

    private fun mapLoginHttpError(exception: HttpException): String {
        val rawErrorBody = exception.response()?.errorBody()?.string()
        return resolveLoginHttpError(exception.code(), rawErrorBody)
    }

    private fun resolveLoginHttpError(statusCode: Int, rawErrorBody: String?): String {
        val backendError = parseBackendError(rawErrorBody)
        val mappedByCode = backendError.code?.let(::mapAuthErrorCode)
        val cleanMessage = backendError.message?.takeUnless(::looksLikeJson)
        val preferred = mappedByCode ?: cleanMessage

        if (statusCode < 500 && !preferred.isNullOrBlank()) return preferred

        return when (statusCode) {
            400 -> BAD_REQUEST_ERROR_MESSAGE
            401 -> UNAUTHORIZED_ERROR_MESSAGE
            403 -> FORBIDDEN_ERROR_MESSAGE
            in 500..599 -> SERVER_ERROR_MESSAGE
            else -> FALLBACK_LOGIN_ERROR_MESSAGE
        }
    }

    private fun parseBackendError(rawErrorBody: String?): BackendError {
        if (rawErrorBody.isNullOrBlank()) return BackendError()

        val trimmed = rawErrorBody.trim()
        return try {
            if (!trimmed.startsWith("{")) return BackendError(message = trimmed)
            val obj = JSONObject(trimmed)
            val code = obj.optString("code").ifBlank { obj.optString("errorCode") }.trim().ifBlank { null }
            val message = obj.optString("message").ifBlank { obj.optString("error") }.trim().ifBlank { null }
            BackendError(code = code, message = message)
        } catch (_: Throwable) {
            BackendError(message = trimmed)
        }
    }

    private fun mapAuthErrorCode(rawCode: String): String? {
        return when (
            rawCode.trim()
                .uppercase()
                .replace("-", "_")
                .replace(" ", "_")
        ) {
            "INVALID_CREDENTIALS",
            "AUTH_INVALID_CREDENTIALS",
            "INCORRECT_EMAIL_OR_PASSWORD",
            "EMAIL_OR_PASSWORD_INCORRECT",
            "UNAUTHORIZED"
            -> UNAUTHORIZED_ERROR_MESSAGE

            else -> null
        }
    }

    private fun looksLikeJson(value: String): Boolean {
        val trimmed = value.trim()
        return (trimmed.startsWith("{") && trimmed.endsWith("}")) ||
            (trimmed.startsWith("[") && trimmed.endsWith("]"))
    }

    private data class BackendError(
        val code: String? = null,
        val message: String? = null,
    )

    companion object {
        private const val MAX_EMAIL_LENGTH = 254
        private const val MAX_PASSWORD_LENGTH = 128
        private val EMAIL_PATTERN =
            Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
        internal const val BAD_REQUEST_ERROR_MESSAGE = "Please check your email and password format."
        internal const val UNAUTHORIZED_ERROR_MESSAGE = "Email or password is incorrect."
        internal const val FORBIDDEN_ERROR_MESSAGE = "Your account cannot sign in right now."
        internal const val SERVER_ERROR_MESSAGE = "Server is having problems. Please try again shortly."
        private const val NETWORK_ERROR_MESSAGE = "Cannot connect to server. Check your internet and try again."
        internal const val FALLBACK_LOGIN_ERROR_MESSAGE = "Login failed. Please try again."
    }
}
