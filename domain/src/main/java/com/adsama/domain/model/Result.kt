package com.adsama.domain.model

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

sealed class Result<out T> {
    data class Loading<T>(val data: T? = null) : Result<T>()
    data class Success<T>(val data: T) : Result<T>()
    data class Error<T>(val error: DomainError, val data: T? = null) : Result<T>()
}

abstract class ResultFlowUseCase<in P, R> {
    operator fun invoke(parameters: P): Flow<Result<R>> = flow {
        emit(Result.Loading())
        // Only execute() is guarded: emitting inside the try would swallow exceptions thrown
        // by downstream collectors, violating Flow's exception transparency.
        // Any failure in a use case becomes a Result.Error rather than an exception thrown at the UI.
        @Suppress("TooGenericExceptionCaught")
        val result: Result<R> = try {
            execute(parameters)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            Result.Error(DomainError.NetworkError(e.message ?: "Network error"))
        } catch (e: Exception) {
            Result.Error(DomainError.from(e))
        }
        emit(result)
    }

    protected abstract suspend fun execute(parameters: P): Result<R>
}
