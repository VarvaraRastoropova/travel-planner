package ru.travelplanner.grpc

import io.grpc.Status
import io.grpc.StatusException
import io.grpc.StatusRuntimeException
import kotlinx.coroutines.CancellationException
import org.slf4j.LoggerFactory
import ru.travelplanner.errors.ConflictException
import ru.travelplanner.errors.ExternalServiceException
import ru.travelplanner.errors.NotFoundException

object GrpcErrors {
    private val logger = LoggerFactory.getLogger(GrpcErrors::class.java)

    suspend fun <T> server(action: suspend () -> T): T {
        try {
            return action()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            val status = when (error) {
                is IllegalArgumentException -> Status.INVALID_ARGUMENT
                is NotFoundException -> Status.NOT_FOUND
                is ConflictException -> Status.ABORTED
                is ExternalServiceException -> Status.FAILED_PRECONDITION
                else -> Status.INTERNAL
            }
            if (status == Status.INTERNAL) logger.error("Unexpected gRPC failure", error)
            val message = if (status == Status.INTERNAL) "Error: Internal service failure." else error.message
            throw status.withDescription(message).asException()
        }
    }

    fun <T> client(action: () -> T): T {
        try {
            return action()
        } catch (error: StatusRuntimeException) {
            throw translate(error.status)
        } catch (error: StatusException) {
            throw translate(error.status)
        }
    }

    private fun translate(status: Status): RuntimeException {
        val message = status.description ?: "Error: Service request failed."
        return when (status.code) {
            Status.Code.INVALID_ARGUMENT -> IllegalArgumentException(message)
            Status.Code.NOT_FOUND -> NotFoundException(message)
            Status.Code.ABORTED -> ConflictException(message)
            Status.Code.FAILED_PRECONDITION -> ExternalServiceException(message)
            Status.Code.DEADLINE_EXCEEDED -> ExternalServiceException("Error: Service request timed out.")
            Status.Code.UNAVAILABLE -> ExternalServiceException("Error: Service is unavailable. $message")
            else -> ExternalServiceException("Error: Service could not complete the request.")
        }
    }
}
