package ru.travelplanner

import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import tools.jackson.databind.json.JsonMapper

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthIntegrationTest {
    @Autowired private lateinit var mvc: MockMvc

    @Autowired private lateinit var jdbc: JdbcTemplate

    @Autowired private lateinit var mapper: JsonMapper

    @BeforeEach
    fun clear() {
        jdbc.update("DELETE FROM trips")
        jdbc.update("DELETE FROM users")
    }

    @Test
    fun registersLogsInAndRevokesToken() {
        val credentials = """{"email":"anna@example.com","password":"password123"}"""
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(credentials)).andExpect(status().isCreated)
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(credentials)).andExpect(status().isConflict)
        val login = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(credentials))
            .andExpect(status().isOk).andReturn()
        val token = mapper.readTree(login.response.contentAsString).path("accessToken").asString()
        mvc.perform(
            get("/api/auth/me").header("Authorization", "Bearer $token"),
        ).andExpect(status().isOk).andExpect(jsonPath("$.email").value("anna@example.com"))
        val hash = jdbc.queryForObject("SELECT password_hash FROM users WHERE email = 'anna@example.com'", String::class.java)
        assertNotEquals("password123", hash)
        mvc.perform(post("/api/auth/logout").header("Authorization", "Bearer $token")).andExpect(status().isNoContent)
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer $token")).andExpect(status().isUnauthorized)
    }

    @Test
    fun rejectsInvalidLoginAndExpiredToken() {
        val credentials = """{"email":"anna@example.com","password":"password123"}"""
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(credentials)).andExpect(status().isCreated)
        mvc.perform(
            post(
                "/api/auth/login",
            ).contentType(MediaType.APPLICATION_JSON).content("""{"email":"anna@example.com","password":"incorrect123"}"""),
        )
            .andExpect(status().isUnauthorized)
        val login = mvc.perform(
            post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(credentials),
        ).andExpect(status().isOk).andReturn()
        val token = mapper.readTree(login.response.contentAsString).path("accessToken").asString()
        jdbc.update("UPDATE access_tokens SET expires_at = CURRENT_TIMESTAMP - INTERVAL '1 second'")
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer $token")).andExpect(status().isUnauthorized)
        mvc.perform(get("/api/trips")).andExpect(status().isUnauthorized)
    }

    @Test
    fun rejectsInvalidRegistrationAndMalformedJson() {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""{"email":"bad","password":"123"}"""))
            .andExpect(status().isBadRequest)
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{"))
            .andExpect(status().isBadRequest)
    }
}
