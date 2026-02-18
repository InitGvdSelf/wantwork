package app.routes

import app.auth.requireUser
import app.auth.respondError
import app.db.Users
import app.models.*
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.transactions.transaction
import java.util.UUID

fun Application.configureProfileRouting() {
    routing {
        route("/profile") {
            authenticate("auth-bearer") {
                get("/me") {
                    val user = call.requireUser()
                    val userId = UUID.fromString(user.id)
                    
                    val profile = transaction {
                        Users.select { Users.id eq userId }
                            .map {
                                ProfileDto(
                                    id = it[Users.id].toString(),
                                    email = it[Users.email],
                                    role = it[Users.role],
                                    fullName = it[Users.fullName],
                                    companyName = it[Users.companyName],
                                    about = it[Users.about],
                                    contacts = it[Users.contacts]
                                )
                            }
                            .firstOrNull()
                    }
                    
                    if (profile == null) {
                        call.respondError(HttpStatusCode.NotFound, "Profile not found")
                        return@get
                    }
                    
                    call.respond(profile)
                }
                
                put("/me") {
                    val user = call.requireUser()
                    val userId = UUID.fromString(user.id)
                    val request = call.receive<UpdateProfileRequest>()
                    
                    // Проверка: для работодателя company не может стать пустой
                    if (user.role == "employer") {
                        val currentCompany = transaction {
                            Users.select { Users.id eq userId }
                                .single()[Users.companyName]
                        }
                        if (request.companyName != null && request.companyName.isBlank()) {
                            call.respondError(HttpStatusCode.BadRequest, "Company name cannot be empty for employers")
                            return@put
                        }
                        // Если передано новое значение company, оно должно быть непустым
                        if (request.companyName != null && request.companyName.trim().isEmpty()) {
                            call.respondError(HttpStatusCode.BadRequest, "Company name cannot be empty for employers")
                            return@put
                        }
                    }
                    
                    transaction {
                        Users.update({ Users.id eq userId }) { update ->
                            if (user.role == "candidate") {
                                request.fullName?.let { update[Users.fullName] = it }
                            } else if (user.role == "employer") {
                                request.companyName?.takeIf { it.isNotBlank() }?.let { update[Users.companyName] = it }
                            }
                            request.about?.let { update[Users.about] = it }
                            request.contacts?.let { update[Users.contacts] = it }
                        }
                    }
                    
                    val updated = transaction {
                        Users.select { Users.id eq userId }
                            .map {
                                ProfileDto(
                                    id = it[Users.id].toString(),
                                    email = it[Users.email],
                                    role = it[Users.role],
                                    fullName = it[Users.fullName],
                                    companyName = it[Users.companyName],
                                    about = it[Users.about],
                                    contacts = it[Users.contacts]
                                )
                            }
                            .first()
                    }
                    
                    call.respond(updated)
                }
            }
        }
    }
}
