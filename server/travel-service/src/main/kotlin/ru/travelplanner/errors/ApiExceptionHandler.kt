package ru.travelplanner.errors

import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.ErrorResponse
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException

@RestControllerAdvice
class ApiExceptionHandler {
    private val logger = LoggerFactory.getLogger(ApiExceptionHandler::class.java)

    @ExceptionHandler(UnauthorizedException::class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    fun handleUnauthorized(error: UnauthorizedException): ApiError = ApiError(error.message ?: "Error: Authentication failed.")

    @ExceptionHandler(Exception::class)
    fun handleUnexpected(error: Exception): ResponseEntity<ApiError> {
        if (error is ErrorResponse) {
            return ResponseEntity.status(error.statusCode).body(ApiError("Error: Request could not be processed."))
        }
        logger.error("Unexpected request failure", error)
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(ApiError("Error: Internal server error."))
    }

    @ExceptionHandler(NotFoundException::class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    fun handleNotFound(error: NotFoundException): ApiError = ApiError(error.message ?: "Error: Resource not found.")

    @ExceptionHandler(ConflictException::class)
    @ResponseStatus(HttpStatus.CONFLICT)
    fun handleConflict(error: ConflictException): ApiError = ApiError(error.message ?: "Error: Resource has already been modified.")

    @ExceptionHandler(IllegalArgumentException::class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    fun handleInvalidArgument(error: IllegalArgumentException): ApiError = ApiError(error.message ?: "Error: Invalid argument.")

    @ExceptionHandler(MethodArgumentNotValidException::class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    fun handleValidation(error: MethodArgumentNotValidException): ApiError {
        val fields = error.bindingResult.fieldErrors.map { it.field }.distinct().joinToString(", ")
        return ApiError("Error: Invalid request fields: $fields.")
    }

    @ExceptionHandler(HttpMessageNotReadableException::class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    fun handleInvalidJson(): ApiError = ApiError("Error: Invalid JSON or request field type.")

    @ExceptionHandler(MethodArgumentTypeMismatchException::class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    fun handleInvalidParameter(): ApiError = ApiError("Error: Invalid URL parameter.")

    @ExceptionHandler(ExternalServiceException::class)
    @ResponseStatus(HttpStatus.BAD_GATEWAY)
    fun handleExternalService(error: ExternalServiceException): ApiError =
        ApiError(error.message ?: "Error: External service request failed.")
}
