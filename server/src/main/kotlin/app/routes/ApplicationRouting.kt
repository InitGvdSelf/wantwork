package app.routes

import app.auth.requireUser
import app.auth.respondError
import app.db.*
import app.models.*
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.like
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.Instant
import java.util.UUID

fun Application.configureApplicationRouting() {
    routing {
        route("/applications") {
            authenticate("auth-bearer") {
                post {
                    val user = call.requireUser()
                    if (user.role != "candidate") {
                        call.respondError(HttpStatusCode.Forbidden, "Only candidates can create applications")
                        return@post
                    }
                    
                    val request = call.receive<CreateApplicationRequest>()
                    
                    // resumeId теперь обязателен
                    if (request.resumeId.isBlank()) {
                        call.respondError(HttpStatusCode.BadRequest, "Resume ID is required")
                        return@post
                    }
                    
                    // Вся логика в одной транзакции
                    val result = transaction {
                        // 1. Валидация vacancy
                        val vacancy = Vacancies.join(Users, JoinType.INNER, Vacancies.employerId, Users.id)
                            .slice(
                                Vacancies.id,
                                Vacancies.employerId,
                                Vacancies.title,
                                Users.companyName
                            )
                            .select { Vacancies.id eq UUID.fromString(request.vacancyId) }
                            .map {
                                Triple(
                                    it[Vacancies.id],
                                    it[Vacancies.employerId],
                                    Pair(it[Vacancies.title], it[Users.companyName])
                                )
                            }
                            .firstOrNull()
                        
                        if (vacancy == null) {
                            return@transaction null
                        }
                        
                        // 2. Валидация resume (должен принадлежать пользователю)
                        val resume = Resumes.select { Resumes.id eq UUID.fromString(request.resumeId) }
                            .firstOrNull()
                        
                        if (resume == null || resume[Resumes.candidateId].value != UUID.fromString(user.id)) {
                            return@transaction null
                        }
                        
                        // 3. Создание Application (инициатор — кандидат)
                        val applicationId = JobApplications.insert {
                            it[id] = UUID.randomUUID()
                            it[vacancyId] = vacancy.first
                            it[candidateId] = UUID.fromString(user.id)
                            it[resumeId] = UUID.fromString(request.resumeId)
                            it[status] = "sent"
                            it[message] = request.message
                            it[initiatorRole] = "candidate"
                            it[createdAt] = Instant.now()
                        }[JobApplications.id]
                        
                        // 4. Создание или получение существующего чата
                        val existingChat = Chats.select {
                            (Chats.vacancyId eq vacancy.first) and
                            (Chats.candidateId eq UUID.fromString(user.id))
                        }.firstOrNull()
                        
                        val chatId = if (existingChat == null) {
                            val newChatId = Chats.insert {
                                it[id] = UUID.randomUUID()
                                it[vacancyId] = vacancy.first
                                it[employerId] = vacancy.second
                                it[candidateId] = UUID.fromString(user.id)
                                it[createdAt] = Instant.now()
                            }[Chats.id]
                            newChatId
                        } else {
                            existingChat[Chats.id]
                        }
                        
                        // 5. Проверка, есть ли уже сообщение "Отклик на вакансию" в этом чате
                        val hasApplicationMessage = Messages.select {
                            (Messages.chatId eq chatId) and
                            (Messages.text like "Отклик на вакансию:%")
                        }.firstOrNull() != null
                        
                        // 6. Создание первого сообщения с резюме (только если его еще нет)
                        if (!hasApplicationMessage) {
                            val resumeText = buildString {
                                append("Отклик на вакансию: ${vacancy.third.first} — ${vacancy.third.second ?: "Не указано"}\n")
                                append("Резюме:\n")
                                append("Имя: ${resume[Resumes.fullName]}\n")
                                append("Позиция: ${resume[Resumes.position]}\n")
                                append("Навыки: ${resume[Resumes.skills]}\n")
                                append("Опыт: ${resume[Resumes.experience]}\n")
                                append("Образование: ${resume[Resumes.education]}\n")
                                append("Контакты: ${resume[Resumes.contacts]}\n")
                            }
                            
                            Messages.insert {
                                it[id] = UUID.randomUUID()
                                it[this.chatId] = chatId
                                it[senderId] = UUID.fromString(user.id)
                                it[text] = resumeText
                                it[createdAt] = Instant.now()
                            }
                        }
                        
                        // 7. Возврат результата
                        Triple(applicationId, chatId, resume)
                    }
                    
                    if (result == null) {
                        call.respondError(HttpStatusCode.BadRequest, "Invalid vacancy or resume ID")
                        return@post
                    }
                    
                    val (applicationId, chatId, _) = result
                    
                    // 8. Формирование ответа
                    val application = transaction {
                        JobApplications.select { JobApplications.id eq applicationId }
                            .map {
                                JobApplicationDto(
                                    id = it[JobApplications.id].toString(),
                                    vacancyId = it[JobApplications.vacancyId].toString(),
                                    candidateId = it[JobApplications.candidateId].toString(),
                                    resumeId = it[JobApplications.resumeId]?.toString(),
                                    status = it[JobApplications.status],
                                    message = it[JobApplications.message],
                                    createdAt = it[JobApplications.createdAt].toString(),
                                    chatId = chatId.toString(),
                                    initiatorRole = it[JobApplications.initiatorRole] ?: "candidate"
                                )
                            }
                            .first()
                    }
                    
                    call.respond(HttpStatusCode.Created, application)
                }
                
                get("/my") {
                    val user = call.requireUser()
                    if (user.role != "candidate") {
                        call.respondError(HttpStatusCode.Forbidden, "Only candidates can view their applications")
                        return@get
                    }
                    
                    val applications: List<JobApplicationDto> = transaction {
                        JobApplications.select { JobApplications.candidateId eq UUID.fromString(user.id) }
                            .orderBy(JobApplications.createdAt to SortOrder.DESC)
                            .map {
                                // Находим chatId для этого отклика
                                val chatId = Chats.select {
                                    (Chats.vacancyId eq it[JobApplications.vacancyId]) and
                                    (Chats.candidateId eq it[JobApplications.candidateId])
                                }.firstOrNull()?.get(Chats.id)?.toString()
                                
                                JobApplicationDto(
                                    id = it[JobApplications.id].toString(),
                                    vacancyId = it[JobApplications.vacancyId].toString(),
                                    candidateId = it[JobApplications.candidateId].toString(),
                                    resumeId = it[JobApplications.resumeId]?.toString(),
                                    status = it[JobApplications.status],
                                    message = it[JobApplications.message],
                                    createdAt = it[JobApplications.createdAt].toString(),
                                    chatId = chatId,
                                    initiatorRole = it[JobApplications.initiatorRole] ?: "candidate"
                                )
                            }
                    }
                    call.respond(applications)
                }

                get("/vacancy/{vacancyId}") {
                    val user = call.requireUser()
                    if (user.role != "employer") {
                        call.respondError(HttpStatusCode.Forbidden, "Only employers can view applications for their vacancies")
                        return@get
                    }
                    
                    val vacancyId = call.parameters["vacancyId"] ?: run {
                        call.respondError(HttpStatusCode.BadRequest, "Missing vacancy ID")
                        return@get
                    }
                    
                    val vacancy = transaction {
                        Vacancies.select { Vacancies.id eq UUID.fromString(vacancyId) }
                            .firstOrNull()
                    }
                    
                    if (vacancy == null) {
                        call.respondError(HttpStatusCode.NotFound, "Vacancy not found")
                        return@get
                    }
                    
                    if (vacancy[Vacancies.employerId].value != UUID.fromString(user.id)) {
                        call.respondError(HttpStatusCode.Forbidden, "You can only view applications for your own vacancies")
                        return@get
                    }
                    
                    val applications: List<JobApplicationDto> = transaction {
                        JobApplications.select { JobApplications.vacancyId eq UUID.fromString(vacancyId) }
                            .orderBy(JobApplications.createdAt to SortOrder.DESC)
                            .map {
                                // Находим chatId для этого отклика
                                val chatId = Chats.select {
                                    (Chats.vacancyId eq it[JobApplications.vacancyId]) and
                                    (Chats.candidateId eq it[JobApplications.candidateId])
                                }.firstOrNull()?.get(Chats.id)?.toString()
                                
                                JobApplicationDto(
                                    id = it[JobApplications.id].toString(),
                                    vacancyId = it[JobApplications.vacancyId].toString(),
                                    candidateId = it[JobApplications.candidateId].toString(),
                                    resumeId = it[JobApplications.resumeId]?.toString(),
                                    status = it[JobApplications.status],
                                    message = it[JobApplications.message],
                                    createdAt = it[JobApplications.createdAt].toString(),
                                    chatId = chatId,
                                    initiatorRole = it[JobApplications.initiatorRole] ?: "candidate"
                                )
                            }
                    }
                    call.respond(applications)
                }

                put("/{id}/status") {
                    val user = call.requireUser()
                    if (user.role != "employer") {
                        call.respondError(HttpStatusCode.Forbidden, "Only employers can update application status")
                        return@put
                    }
                    
                    val id = call.parameters["id"] ?: run {
                        call.respondError(HttpStatusCode.BadRequest, "Missing application ID")
                        return@put
                    }
                    
                    val request = call.receive<UpdateApplicationStatusRequest>()
                    
                    if (request.status !in listOf("sent", "in_review", "accepted", "rejected")) {
                        call.respondError(HttpStatusCode.BadRequest, "Invalid status. Must be: sent, in_review, accepted, or rejected")
                        return@put
                    }
                    
                    val application = transaction {
                        JobApplications.select { JobApplications.id eq UUID.fromString(id) }
                            .firstOrNull()
                    }
                    
                    if (application == null) {
                        call.respondError(HttpStatusCode.NotFound, "Application not found")
                        return@put
                    }
                    
                    val vacancy = transaction {
                        Vacancies.select { Vacancies.id eq application[JobApplications.vacancyId].value }
                            .firstOrNull()
                    }
                    
                    if (vacancy == null || vacancy[Vacancies.employerId].value != UUID.fromString(user.id)) {
                        call.respondError(HttpStatusCode.Forbidden, "You can only update applications for your own vacancies")
                        return@put
                    }
                    
                    transaction {
                        JobApplications.update({ JobApplications.id eq UUID.fromString(id) }) {
                            it[status] = request.status
                        }
                    }
                    
                    val updated = transaction {
                        val app = JobApplications.select { JobApplications.id eq UUID.fromString(id) }.first()
                        // Находим chatId для этого отклика
                        val chatId = Chats.select {
                            (Chats.vacancyId eq app[JobApplications.vacancyId]) and
                            (Chats.candidateId eq app[JobApplications.candidateId])
                        }.firstOrNull()?.get(Chats.id)?.toString()
                        
                        JobApplicationDto(
                            id = app[JobApplications.id].toString(),
                            vacancyId = app[JobApplications.vacancyId].toString(),
                            candidateId = app[JobApplications.candidateId].toString(),
                            resumeId = app[JobApplications.resumeId]?.toString(),
                            status = app[JobApplications.status],
                            message = app[JobApplications.message],
                            createdAt = app[JobApplications.createdAt].toString(),
                            chatId = chatId,
                            initiatorRole = app[JobApplications.initiatorRole] ?: "candidate"
                        )
                    }

                    call.respond(updated)
                }
            }
        }
    }
}
