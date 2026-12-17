package ru.travelplanner.users.api

import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import ru.travelplanner.errors.NotFoundException
import ru.travelplanner.users.application.AuthService
import ru.travelplanner.users.domain.User
import ru.travelplanner.users.domain.UserRepository
import java.security.Principal
import java.util.UUID

@RestController
@RequestMapping("/api/auth")
class AuthController(private val auth: AuthService, private val users: UserRepository) {
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    fun register(@RequestBody request: AuthRequest): User = auth.register(request.email, request.password)

    @PostMapping("/login")
    fun login(@RequestBody request: AuthRequest): AuthResponse {
        val result = auth.login(request.email, request.password)
        return AuthResponse(result.first, result.second)
    }

    @GetMapping("/me")
    fun me(principal: Principal): User =
        users.findById(UUID.fromString(principal.name)) ?: throw NotFoundException("Error: User not found.")

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun logout(@RequestHeader("Authorization") header: String) {
        auth.logout(header.removePrefix("Bearer "))
    }
}
