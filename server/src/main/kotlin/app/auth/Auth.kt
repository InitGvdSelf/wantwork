package app.auth

import app.db.Tokens
import app.db.Users
import app.models.ErrorResponse
import app.models.UserDto
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.response.*
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.transactions.transaction
import java.util.UUID

data class UserPrincipal(val user: UserDto)

fun Application.configureAuth() {
    install(Authentication) {
        bearer("auth-bearer") {
            authenticate { tokenCredential ->
                val token = tokenCredential.token
                val user = getUserByToken(token)
                if (user != null) {
                    UserPrincipal(user)
                } else {
                    null
                }
            }
        }
    }
}

fun getUserByToken(token: String): UserDto? {
    return transaction {
        Tokens.join(Users, JoinType.INNER, Tokens.userId, Users.id)
            .select { Tokens.token eq token }
            .map {
                UserDto(
                    id = it[Users.id].toString(),
                    email = it[Users.email],
                    role = it[Users.role]
                )
            }
            .firstOrNull()
    }
}

fun ApplicationCall.getCurrentUser(): UserDto? {
    return principal<UserPrincipal>()?.user
}

fun ApplicationCall.requireUser(): UserDto {
    return getCurrentUser() ?: throw IllegalStateException("User not authenticated")
}

suspend fun ApplicationCall.respondError(status: HttpStatusCode, message: String) {
    respond(status, ErrorResponse(message))
}
