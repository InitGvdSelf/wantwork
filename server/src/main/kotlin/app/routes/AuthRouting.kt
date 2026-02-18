package app.routes

import app.auth.respondError
import app.db.Tokens
import app.db.Users
import app.models.*
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.Instant
import java.util.UUID

fun Application.configureAuthRouting() {
    routing {
        post("/register") {
            val request = call.receive<RegisterRequest>()
            
            if (request.role !in listOf("employer", "candidate")) {
                call.respondError(HttpStatusCode.BadRequest, "Invalid role. Must be 'employer' or 'candidate'")
                return@post
            }
            
            if (!request.email.contains("@")) {
                call.respondError(HttpStatusCode.BadRequest, "Invalid email format")
                return@post
            }
            
            // Валидация company для работодателя
            if (request.role == "employer") {
                if (request.company.isNullOrBlank()) {
                    call.respondError(HttpStatusCode.BadRequest, "Company name is required for employers")
                    return@post
                }
            }
            
            val existingUser = transaction {
                Users.select { Users.email eq request.email.lowercase() }
                    .firstOrNull()
            }
            
            if (existingUser != null) {
                call.respondError(HttpStatusCode.Conflict, "User with this email already exists")
                return@post
            }
            
            val userId = transaction {
                Users.insertAndGetId {
                    it[email] = request.email.lowercase()
                    it[password] = request.password
                    it[role] = request.role
                    it[companyName] = if (request.role == "employer") request.company else null
                    it[createdAt] = Instant.now()
                }
            }
            
            val token = UUID.randomUUID().toString()
            transaction {
                Tokens.insert {
                    it[id] = UUID.randomUUID()
                    it[this.userId] = userId
                    it[this.token] = token
                    it[createdAt] = Instant.now()
                }
            }
            
            val user = transaction {
                Users.select { Users.id eq userId }
                    .map {
                        UserDto(
                            id = it[Users.id].toString(),
                            email = it[Users.email],
                            role = it[Users.role],
                            company = it[Users.companyName]
                        )
                    }
                    .first()
            }
            
            call.respond(HttpStatusCode.Created, AuthResponse(token = token, user = user))
        }
        
        post("/login") {
            val request = call.receive<LoginRequest>()
            
            val user = transaction {
                Users.select { Users.email eq request.email.lowercase() }
                    .map {
                        UserDto(
                            id = it[Users.id].toString(),
                            email = it[Users.email],
                            role = it[Users.role],
                            company = it[Users.companyName]
                        ) to it[Users.password]
                    }
                    .firstOrNull()
            }
            
            if (user == null || user.second != request.password) {
                call.respondError(HttpStatusCode.Unauthorized, "Invalid email or password")
                return@post
            }
            
            val token = UUID.randomUUID().toString()
            val userIdEntityId = transaction {
                Users.select { Users.id eq UUID.fromString(user.first.id) }
                    .single()[Users.id]
            }
            
            transaction {
                Tokens.deleteWhere { Tokens.userId eq userIdEntityId }
                Tokens.insert {
                    it[id] = UUID.randomUUID()
                    it[this.userId] = userIdEntityId
                    it[this.token] = token
                    it[createdAt] = Instant.now()
                }
            }
            
            call.respond(AuthResponse(token = token, user = user.first))
        }
    }
}
