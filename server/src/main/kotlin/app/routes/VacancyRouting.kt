package app.routes

import app.auth.requireUser
import app.auth.respondError
import app.db.*
import app.models.*
import org.jetbrains.exposed.sql.JoinType
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.Instant
import java.util.UUID

fun Application.configureVacancyRouting() {
    routing {
        route("/vacancies") {
            get("/all") {
                val vacancies = transaction {
                    Vacancies.join(Users, JoinType.INNER, Vacancies.employerId, Users.id)
                        .slice(
                            Vacancies.id,
                            Vacancies.employerId,
                            Vacancies.title,
                            Vacancies.description,
                            Vacancies.location,
                            Vacancies.salaryFrom,
                            Vacancies.salaryTo,
                            Vacancies.createdAt,
                            Users.companyName
                        )
                        .selectAll()
                        .orderBy(Vacancies.createdAt to SortOrder.DESC)
                        .map {
                            VacancyDto(
                                id = it[Vacancies.id].toString(),
                                employerId = it[Vacancies.employerId].toString(),
                                companyName = it[Users.companyName],
                                title = it[Vacancies.title],
                                description = it[Vacancies.description],
                                location = it[Vacancies.location],
                                salaryFrom = it[Vacancies.salaryFrom],
                                salaryTo = it[Vacancies.salaryTo],
                                createdAt = it[Vacancies.createdAt].toString()
                            )
                        }
                }
                call.respond(vacancies)
            }
            
            authenticate("auth-bearer") {
                get("/my") {
                    val user = call.requireUser()
                    if (user.role != "employer") {
                        call.respondError(HttpStatusCode.Forbidden, "Only employers can view their vacancies")
                        return@get
                    }
                    
                    val vacancies = transaction {
                        Vacancies.join(Users, JoinType.INNER, Vacancies.employerId, Users.id)
                            .slice(
                                Vacancies.id,
                                Vacancies.employerId,
                                Vacancies.title,
                                Vacancies.description,
                                Vacancies.location,
                                Vacancies.salaryFrom,
                                Vacancies.salaryTo,
                                Vacancies.createdAt,
                                Users.companyName
                            )
                            .select { Vacancies.employerId eq UUID.fromString(user.id) }
                            .orderBy(Vacancies.createdAt to SortOrder.DESC)
                            .map {
                                VacancyDto(
                                    id = it[Vacancies.id].toString(),
                                    employerId = it[Vacancies.employerId].toString(),
                                    companyName = it[Users.companyName],
                                    title = it[Vacancies.title],
                                    description = it[Vacancies.description],
                                    location = it[Vacancies.location],
                                    salaryFrom = it[Vacancies.salaryFrom],
                                    salaryTo = it[Vacancies.salaryTo],
                                    createdAt = it[Vacancies.createdAt].toString()
                                )
                            }
                    }
                    call.respond(vacancies)
                }
                
                post {
                    val user = call.requireUser()
                    if (user.role != "employer") {
                        call.respondError(HttpStatusCode.Forbidden, "Only employers can create vacancies")
                        return@post
                    }
                    
                    val request = call.receive<CreateVacancyRequest>()
                    
                    if (request.title.isBlank()) {
                        call.respondError(HttpStatusCode.BadRequest, "Title cannot be empty")
                        return@post
                    }
                    
                    val vacancyId = transaction {
                        Vacancies.insert {
                            it[id] = UUID.randomUUID()
                            it[employerId] = UUID.fromString(user.id)
                            it[title] = request.title
                            it[description] = request.description
                            it[location] = request.location
                            it[salaryFrom] = request.salaryFrom
                            it[salaryTo] = request.salaryTo
                            it[createdAt] = Instant.now()
                        }[Vacancies.id]
                    }
                    
                    val vacancy = transaction {
                        Vacancies.join(Users, JoinType.INNER, Vacancies.employerId, Users.id)
                            .slice(
                                Vacancies.id,
                                Vacancies.employerId,
                                Vacancies.title,
                                Vacancies.description,
                                Vacancies.location,
                                Vacancies.salaryFrom,
                                Vacancies.salaryTo,
                                Vacancies.createdAt,
                                Users.companyName
                            )
                            .select { Vacancies.id eq vacancyId }
                            .map {
                                VacancyDto(
                                    id = it[Vacancies.id].toString(),
                                    employerId = it[Vacancies.employerId].toString(),
                                    companyName = it[Users.companyName],
                                    title = it[Vacancies.title],
                                    description = it[Vacancies.description],
                                    location = it[Vacancies.location],
                                    salaryFrom = it[Vacancies.salaryFrom],
                                    salaryTo = it[Vacancies.salaryTo],
                                    createdAt = it[Vacancies.createdAt].toString()
                                )
                            }
                            .first()
                    }
                    
                    call.respond(HttpStatusCode.Created, vacancy)
                }
            }
            
            get("/{id}") {
                val id = call.parameters["id"] ?: run {
                    call.respondError(HttpStatusCode.BadRequest, "Missing vacancy ID")
                    return@get
                }
                
                val vacancy = transaction {
                    Vacancies.join(Users, JoinType.INNER, Vacancies.employerId, Users.id)
                        .slice(
                            Vacancies.id,
                            Vacancies.employerId,
                            Vacancies.title,
                            Vacancies.description,
                            Vacancies.location,
                            Vacancies.salaryFrom,
                            Vacancies.salaryTo,
                            Vacancies.createdAt,
                            Users.companyName
                        )
                        .select { Vacancies.id eq UUID.fromString(id) }
                        .map {
                            VacancyDto(
                                id = it[Vacancies.id].toString(),
                                employerId = it[Vacancies.employerId].toString(),
                                companyName = it[Users.companyName],
                                title = it[Vacancies.title],
                                description = it[Vacancies.description],
                                location = it[Vacancies.location],
                                salaryFrom = it[Vacancies.salaryFrom],
                                salaryTo = it[Vacancies.salaryTo],
                                createdAt = it[Vacancies.createdAt].toString()
                            )
                        }
                        .firstOrNull()
                }
                
                if (vacancy == null) {
                    call.respondError(HttpStatusCode.NotFound, "Vacancy not found")
                    return@get
                }
                
                call.respond(vacancy)
            }
            
            get("/search") {
                val query = call.request.queryParameters["query"] ?: run {
                    call.respondError(HttpStatusCode.BadRequest, "Missing query parameter")
                    return@get
                }
                
                val queryLower = query.lowercase()
                val vacancies = transaction {
                    Vacancies.join(Users, JoinType.INNER, Vacancies.employerId, Users.id)
                        .slice(
                            Vacancies.id,
                            Vacancies.employerId,
                            Vacancies.title,
                            Vacancies.description,
                            Vacancies.location,
                            Vacancies.salaryFrom,
                            Vacancies.salaryTo,
                            Vacancies.createdAt,
                            Users.companyName
                        )
                        .selectAll()
                        .map {
                            VacancyDto(
                                id = it[Vacancies.id].toString(),
                                employerId = it[Vacancies.employerId].toString(),
                                companyName = it[Users.companyName],
                                title = it[Vacancies.title],
                                description = it[Vacancies.description],
                                location = it[Vacancies.location],
                                salaryFrom = it[Vacancies.salaryFrom],
                                salaryTo = it[Vacancies.salaryTo],
                                createdAt = it[Vacancies.createdAt].toString()
                            )
                        }
                        .filter {
                            it.title.lowercase().contains(queryLower) ||
                            it.description.lowercase().contains(queryLower) ||
                            (it.companyName?.lowercase()?.contains(queryLower) == true)
                        }
                        .sortedByDescending { it.createdAt }
                }
                call.respond(vacancies)
            }
            
            authenticate("auth-bearer") {
                put("/{id}") {
                    val user = call.requireUser()
                    if (user.role != "employer") {
                        call.respondError(HttpStatusCode.Forbidden, "Only employers can update vacancies")
                        return@put
                    }
                    
                    val id = call.parameters["id"] ?: run {
                        call.respondError(HttpStatusCode.BadRequest, "Missing vacancy ID")
                        return@put
                    }
                    
                    val request = call.receive<UpdateVacancyRequest>()
                    
                    val vacancy = transaction {
                        Vacancies.select { Vacancies.id eq UUID.fromString(id) }
                            .firstOrNull()
                    }
                    
                    if (vacancy == null) {
                        call.respondError(HttpStatusCode.NotFound, "Vacancy not found")
                        return@put
                    }
                    
                    if (vacancy[Vacancies.employerId].value != UUID.fromString(user.id)) {
                        call.respondError(HttpStatusCode.Forbidden, "You can only update your own vacancies")
                        return@put
                    }
                    
                    transaction {
                        Vacancies.update({ Vacancies.id eq UUID.fromString(id) }) { update ->
                            request.title?.let { update[Vacancies.title] = it }
                            request.description?.let { update[Vacancies.description] = it }
                            request.location?.let { update[Vacancies.location] = it }
                            request.salaryFrom?.let { update[Vacancies.salaryFrom] = it }
                            request.salaryTo?.let { update[Vacancies.salaryTo] = it }
                        }
                    }
                    
                    val updated = transaction {
                        Vacancies.join(Users, JoinType.INNER, Vacancies.employerId, Users.id)
                            .slice(
                                Vacancies.id,
                                Vacancies.employerId,
                                Vacancies.title,
                                Vacancies.description,
                                Vacancies.location,
                                Vacancies.salaryFrom,
                                Vacancies.salaryTo,
                                Vacancies.createdAt,
                                Users.companyName
                            )
                            .select { Vacancies.id eq UUID.fromString(id) }
                            .map {
                                VacancyDto(
                                    id = it[Vacancies.id].toString(),
                                    employerId = it[Vacancies.employerId].toString(),
                                    companyName = it[Users.companyName],
                                    title = it[Vacancies.title],
                                    description = it[Vacancies.description],
                                    location = it[Vacancies.location],
                                    salaryFrom = it[Vacancies.salaryFrom],
                                    salaryTo = it[Vacancies.salaryTo],
                                    createdAt = it[Vacancies.createdAt].toString()
                                )
                            }
                            .first()
                    }
                    
                    call.respond(updated)
                }
                
                delete("/{id}") {
                    val user = call.requireUser()
                    if (user.role != "employer") {
                        call.respondError(HttpStatusCode.Forbidden, "Only employers can delete vacancies")
                        return@delete
                    }
                    
                    val id = call.parameters["id"] ?: run {
                        call.respondError(HttpStatusCode.BadRequest, "Missing vacancy ID")
                        return@delete
                    }
                    
                    val vacancy = transaction {
                        Vacancies.select { Vacancies.id eq UUID.fromString(id) }
                            .firstOrNull()
                    }
                    
                    if (vacancy == null) {
                        call.respondError(HttpStatusCode.NotFound, "Vacancy not found")
                        return@delete
                    }
                    
                    if (vacancy[Vacancies.employerId].value != UUID.fromString(user.id)) {
                        call.respondError(HttpStatusCode.Forbidden, "You can only delete your own vacancies")
                        return@delete
                    }
                    
                    // Удаляем в транзакции: сначала связанные сущности, потом вакансию
                    transaction {
                        val vacancyId = UUID.fromString(id)
                        // Удаляем сообщения в чатах этой вакансии
                        val chatIds = Chats.select { Chats.vacancyId eq vacancyId }
                            .map { it[Chats.id] }
                        for (chatId in chatIds) {
                            Messages.deleteWhere { Messages.chatId eq chatId }
                        }
                        // Удаляем чаты
                        Chats.deleteWhere { Chats.vacancyId eq vacancyId }
                        // Удаляем отклики (applications) - каскад должен сработать, но на всякий случай
                        JobApplications.deleteWhere { JobApplications.vacancyId eq vacancyId }
                        // Удаляем вакансию
                        Vacancies.deleteWhere { Vacancies.id eq vacancyId }
                    }
                    
                    call.respond(HttpStatusCode.NoContent)
                }
            }
        }
    }
}
