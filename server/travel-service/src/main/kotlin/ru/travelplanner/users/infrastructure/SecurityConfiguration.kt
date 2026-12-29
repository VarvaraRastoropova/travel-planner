package ru.travelplanner.users.infrastructure

import io.swagger.v3.oas.annotations.OpenAPIDefinition
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType
import io.swagger.v3.oas.annotations.security.SecurityRequirement
import io.swagger.v3.oas.annotations.security.SecurityScheme
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter
import ru.travelplanner.users.application.AuthService

@Configuration
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer")
@OpenAPIDefinition(security = [SecurityRequirement(name = "bearerAuth")])
class SecurityConfiguration {
    @Bean
    fun passwordEncoder(): PasswordEncoder = BCryptPasswordEncoder()

    @Bean
    fun securityFilterChain(http: HttpSecurity, auth: AuthService): SecurityFilterChain = http.csrf { it.disable() }
        .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
        .authorizeHttpRequests {
            it.requestMatchers("/swagger-ui/**", "/v3/api-docs/**", "/error").permitAll()
            it.requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login").permitAll()
            it.anyRequest().authenticated()
        }
        .exceptionHandling {
            it.authenticationEntryPoint { _, response, _ ->
                response.status = 401
                response.contentType = "application/json"
                response.writer.write("{\"message\":\"Error: Authentication is required.\"}")
            }
            it.accessDeniedHandler { _, response, _ ->
                response.status = 403
                response.contentType = "application/json"
                response.writer.write("{\"message\":\"Error: Access denied.\"}")
            }
        }
        .addFilterBefore(BearerTokenFilter(auth), UsernamePasswordAuthenticationFilter::class.java)
        .build()
}
