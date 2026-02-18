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
import org.jetbrains.exposed.sql.JoinType
import java.time.Instant
import java.util.UUID

private sealed interface RespondToResumeResult {
    data class Ok(val chatId: String) : RespondToResumeResult
    data class Err(val code: HttpStatusCode, val message: String) : RespondToResumeResult
}

fun Application.configureResumeRouting() {
    routing {
        route("/resumes") {
            // Публичные эндпоинты для работодателей
            get("/all") {
                val resumes = transaction {
                    Resumes.selectAll()
                        .orderBy(Resumes.updatedAt to SortOrder.DESC)
                        .map {
                            ResumeDto(
                                id = it[Resumes.id].toString(),
                                candidateId = it[Resumes.candidateId].toString(),
                                fullName = it[Resumes.fullName],
                                position = it[Resumes.position],
                                skills = it[Resumes.skills],
                                experience = it[Resumes.experience],
                                education = it[Resumes.education],
                                contacts = it[Resumes.contacts],
                                updatedAt = it[Resumes.updatedAt].toString()
                            )
                        }
                }
                call.respond(resumes)
            }
            
            get("/search") {
                val query = call.request.queryParameters["query"] ?: ""
                val resumes = transaction {
                    if (query.isBlank()) {
                        Resumes.selectAll()
                            .orderBy(Resumes.updatedAt to SortOrder.DESC)
                            .map {
                                ResumeDto(
                                    id = it[Resumes.id].toString(),
                                    candidateId = it[Resumes.candidateId].toString(),
                                    fullName = it[Resumes.fullName],
                                    position = it[Resumes.position],
                                    skills = it[Resumes.skills],
                                    experience = it[Resumes.experience],
                                    education = it[Resumes.education],
                                    contacts = it[Resumes.contacts],
                                    updatedAt = it[Resumes.updatedAt].toString()
                                )
                            }
                    } else {
                        val searchPattern = "%${query.lowercase()}%"
                        Resumes.select {
                            (Resumes.position.lowerCase() like searchPattern) or
                            (Resumes.skills.lowerCase() like searchPattern) or
                            (Resumes.fullName.lowerCase() like searchPattern) or
                            (Resumes.experience.lowerCase() like searchPattern) or
                            (Resumes.education.lowerCase() like searchPattern)
                        }
                        .orderBy(Resumes.updatedAt to SortOrder.DESC)
                        .map {
                            ResumeDto(
                                id = it[Resumes.id].toString(),
                                candidateId = it[Resumes.candidateId].toString(),
                                fullName = it[Resumes.fullName],
                                position = it[Resumes.position],
                                skills = it[Resumes.skills],
                                experience = it[Resumes.experience],
                                education = it[Resumes.education],
                                contacts = it[Resumes.contacts],
                                updatedAt = it[Resumes.updatedAt].toString()
                            )
                        }
                    }
                }
                call.respond(resumes)
            }
            
            get("/{id}") {
                val id = call.parameters["id"] ?: run {
                    call.respondError(HttpStatusCode.BadRequest, "Missing resume ID")
                    return@get
                }
                
                val resume = transaction {
                    Resumes.select { Resumes.id eq UUID.fromString(id) }
                        .map {
                            ResumeDto(
                                id = it[Resumes.id].toString(),
                                candidateId = it[Resumes.candidateId].toString(),
                                fullName = it[Resumes.fullName],
                                position = it[Resumes.position],
                                skills = it[Resumes.skills],
                                experience = it[Resumes.experience],
                                education = it[Resumes.education],
                                contacts = it[Resumes.contacts],
                                updatedAt = it[Resumes.updatedAt].toString()
                            )
                        }
                        .firstOrNull()
                }
                
                if (resume == null) {
                    call.respondError(HttpStatusCode.NotFound, "Resume not found")
                    return@get
                }
                
                call.respond(resume)
            }
            
            authenticate("auth-bearer") {
                get("/my") {
                    val user = call.requireUser()
                    if (user.role != "candidate") {
                        call.respondError(HttpStatusCode.Forbidden, "Only candidates can view their resumes")
                        return@get
                    }
                    
                    val resumes = transaction {
                        Resumes.select { Resumes.candidateId eq UUID.fromString(user.id) }
                            .orderBy(Resumes.updatedAt to SortOrder.DESC)
                            .map {
                                ResumeDto(
                                    id = it[Resumes.id].toString(),
                                    candidateId = it[Resumes.candidateId].toString(),
                                    fullName = it[Resumes.fullName],
                                    position = it[Resumes.position],
                                    skills = it[Resumes.skills],
                                    experience = it[Resumes.experience],
                                    education = it[Resumes.education],
                                    contacts = it[Resumes.contacts],
                                    updatedAt = it[Resumes.updatedAt].toString()
                                )
                            }
                    }
                    
                    call.respond(resumes)
                }
                
                post {
                    val user = call.requireUser()
                    if (user.role != "candidate") {
                        call.respondError(HttpStatusCode.Forbidden, "Only candidates can create resumes")
                        return@post
                    }
                    
                    val request = call.receive<CreateResumeRequest>()
                    
                    // Убрана проверка на существующее резюме - теперь можно создавать несколько
                    val resumeId = transaction {
                        Resumes.insert {
                            it[id] = UUID.randomUUID()
                            it[candidateId] = UUID.fromString(user.id)
                            it[fullName] = request.fullName
                            it[position] = request.position
                            it[skills] = request.skills
                            it[experience] = request.experience
                            it[education] = request.education
                            it[contacts] = request.contacts
                            it[updatedAt] = Instant.now()
                        }[Resumes.id]
                    }
                    
                    val resume = transaction {
                        Resumes.select { Resumes.id eq resumeId }
                            .map {
                                ResumeDto(
                                    id = it[Resumes.id].toString(),
                                    candidateId = it[Resumes.candidateId].toString(),
                                    fullName = it[Resumes.fullName],
                                    position = it[Resumes.position],
                                    skills = it[Resumes.skills],
                                    experience = it[Resumes.experience],
                                    education = it[Resumes.education],
                                    contacts = it[Resumes.contacts],
                                    updatedAt = it[Resumes.updatedAt].toString()
                                )
                            }
                            .first()
                    }
                    
                    call.respond(HttpStatusCode.Created, resume)
                }
                
                put("/{id}") {
                    val user = call.requireUser()
                    if (user.role != "candidate") {
                        call.respondError(HttpStatusCode.Forbidden, "Only candidates can update resumes")
                        return@put
                    }
                    
                    val id = call.parameters["id"] ?: run {
                        call.respondError(HttpStatusCode.BadRequest, "Missing resume ID")
                        return@put
                    }
                    
                    val request = call.receive<UpdateResumeRequest>()
                    
                    val resume = transaction {
                        Resumes.select { Resumes.id eq UUID.fromString(id) }
                            .firstOrNull()
                    }
                    
                    if (resume == null) {
                        call.respondError(HttpStatusCode.NotFound, "Resume not found")
                        return@put
                    }
                    
                    if (resume[Resumes.candidateId].value != UUID.fromString(user.id)) {
                        call.respondError(HttpStatusCode.Forbidden, "You can only update your own resume")
                        return@put
                    }
                    
                    transaction {
                        Resumes.update({ Resumes.id eq UUID.fromString(id) }) { update ->
                            request.fullName?.let { update[Resumes.fullName] = it }
                            request.position?.let { update[Resumes.position] = it }
                            request.skills?.let { update[Resumes.skills] = it }
                            request.experience?.let { update[Resumes.experience] = it }
                            request.education?.let { update[Resumes.education] = it }
                            request.contacts?.let { update[Resumes.contacts] = it }
                            update[Resumes.updatedAt] = Instant.now()
                        }
                    }
                    
                    val updated = transaction {
                        Resumes.select { Resumes.id eq UUID.fromString(id) }
                            .map {
                                ResumeDto(
                                    id = it[Resumes.id].toString(),
                                    candidateId = it[Resumes.candidateId].toString(),
                                    fullName = it[Resumes.fullName],
                                    position = it[Resumes.position],
                                    skills = it[Resumes.skills],
                                    experience = it[Resumes.experience],
                                    education = it[Resumes.education],
                                    contacts = it[Resumes.contacts],
                                    updatedAt = it[Resumes.updatedAt].toString()
                                )
                            }
                            .first()
                    }
                    
                    call.respond(updated)
                }
                
                delete("/{id}") {
                    val user = call.requireUser()
                    if (user.role != "candidate") {
                        call.respondError(HttpStatusCode.Forbidden, "Only candidates can delete resumes")
                        return@delete
                    }
                    
                    val id = call.parameters["id"] ?: run {
                        call.respondError(HttpStatusCode.BadRequest, "Missing resume ID")
                        return@delete
                    }
                    
                    val resume = transaction {
                        Resumes.select { Resumes.id eq UUID.fromString(id) }
                            .firstOrNull()
                    }
                    
                    if (resume == null) {
                        call.respondError(HttpStatusCode.NotFound, "Resume not found")
                        return@delete
                    }
                    
                    if (resume[Resumes.candidateId].value != UUID.fromString(user.id)) {
                        call.respondError(HttpStatusCode.Forbidden, "You can only delete your own resume")
                        return@delete
                    }
                    
                    transaction {
                        Resumes.deleteWhere { Resumes.id eq UUID.fromString(id) }
                    }
                    
                    call.respond(HttpStatusCode.NoContent)
                }

                // Отклик работодателя на резюме
                post("/{resumeId}/respond") {
                    val user = call.requireUser()
                    if (user.role != "employer") {
                        call.respondError(HttpStatusCode.Forbidden, "Only employers can respond to resumes")
                        return@post
                    }

                    val resumeIdStr = call.parameters["resumeId"] ?: run {
                        call.respondError(HttpStatusCode.BadRequest, "Missing resume ID")
                        return@post
                    }

                    val request = call.receive<RespondToResumeRequest>()
                    if (request.vacancyId.isBlank()) {
                        call.respondError(HttpStatusCode.BadRequest, "Vacancy ID is required")
                        return@post
                    }

                    // Чтобы не падать на UUID.fromString(...)
                    val resumeId = runCatching { UUID.fromString(resumeIdStr) }.getOrNull() ?: run {
                        call.respondError(HttpStatusCode.BadRequest, "Invalid resume ID")
                        return@post
                    }
                    val vacancyId = runCatching { UUID.fromString(request.vacancyId) }.getOrNull() ?: run {
                        call.respondError(HttpStatusCode.BadRequest, "Invalid vacancy ID")
                        return@post
                    }
                    val employerId = UUID.fromString(user.id)

                    val result: RespondToResumeResult = transaction {
                        // 1. Валидация резюме
                        val resume = Resumes.select { Resumes.id eq resumeId }
                            .firstOrNull()
                            ?: return@transaction RespondToResumeResult.Err(HttpStatusCode.NotFound, "Resume not found")

                        val candidateId = resume[Resumes.candidateId].value

                        // 2. Валидация вакансии (должна принадлежать работодателю)
                        val vacancy = Vacancies.select { Vacancies.id eq vacancyId }
                            .firstOrNull()
                            ?: return@transaction RespondToResumeResult.Err(HttpStatusCode.NotFound, "Vacancy not found")

                        if (vacancy[Vacancies.employerId].value != employerId) {
                            return@transaction RespondToResumeResult.Err(HttpStatusCode.Forbidden, "You can only use your own vacancies")
                        }

                        // 3. Получаем информацию о вакансии и компании
                        val vacancyInfo = Vacancies.join(Users, JoinType.INNER, Vacancies.employerId, Users.id)
                            .slice(
                                Vacancies.title,
                                Vacancies.description,
                                Vacancies.location,
                                Vacancies.salaryFrom,
                                Vacancies.salaryTo,
                                Users.companyName
                            )
                            .select { Vacancies.id eq vacancyId }
                            .map {
                                Triple(
                                    it[Vacancies.title],
                                    it[Vacancies.description],
                                    Triple(
                                        it[Users.companyName] ?: "Не указано",
                                        it[Vacancies.location],
                                        Pair(it[Vacancies.salaryFrom], it[Vacancies.salaryTo])
                                    )
                                )
                            }
                            .firstOrNull()
                            ?: return@transaction RespondToResumeResult.Err(HttpStatusCode.NotFound, "Vacancy info not found")

                        // 4. Создание или получение существующего чата
                        val existingChat = Chats.select {
                            (Chats.vacancyId eq vacancyId) and (Chats.candidateId eq candidateId)
                        }.firstOrNull()

                        val chatId = if (existingChat == null) {
                            Chats.insert {
                                it[id] = UUID.randomUUID()
                                it[this.vacancyId] = vacancyId
                                it[this.employerId] = employerId
                                it[this.candidateId] = candidateId
                                it[createdAt] = Instant.now()
                            }[Chats.id]
                        } else {
                            existingChat[Chats.id]
                        }

                        // 5. Проверка наличия первого сообщения о вакансии
                        val hasVacancyMessage = Messages.select {
                            (Messages.chatId eq chatId) and
                                    (Messages.senderId eq employerId) and
                                    (Messages.text like "Предложение вакансии:%")
                        }.firstOrNull() != null

                        // 6. Создание первого сообщения с вакансией (только если его еще нет)
                        if (!hasVacancyMessage) {
                            val vacancyText = buildString {
                                append("Предложение вакансии: ${vacancyInfo.first} — ${vacancyInfo.third.first}\n")
                                append("Вакансия:\n")
                                append("Название: ${vacancyInfo.first}\n")
                                append("Описание: ${vacancyInfo.second ?: "Не указано"}\n")
                                append("Локация: ${vacancyInfo.third.second ?: "Не указано"}\n")
                                val salaryStr = when {
                                    vacancyInfo.third.third.first != null && vacancyInfo.third.third.second != null ->
                                        "${vacancyInfo.third.third.first} - ${vacancyInfo.third.third.second}"
                                    vacancyInfo.third.third.first != null ->
                                        "от ${vacancyInfo.third.third.first}"
                                    vacancyInfo.third.third.second != null ->
                                        "до ${vacancyInfo.third.third.second}"
                                    else -> "Не указана"
                                }
                                append("Зарплата: $salaryStr\n")
                                append("Компания: ${vacancyInfo.third.first}\n")
                            }

                            Messages.insert {
                                it[id] = UUID.randomUUID()
                                it[this.chatId] = chatId
                                it[senderId] = employerId
                                it[text] = vacancyText
                                it[createdAt] = Instant.now()
                            }
                        }

                        // 7. Создание записи в applications (инициатор — работодатель), если ещё нет для этой пары
                        val existingApp = JobApplications.select {
                            (JobApplications.vacancyId eq vacancyId) and (JobApplications.candidateId eq candidateId)
                        }.orderBy(JobApplications.createdAt to SortOrder.DESC).limit(1).firstOrNull()

                        if (existingApp == null) {
                            JobApplications.insert {
                                it[id] = UUID.randomUUID()
                                it[JobApplications.vacancyId] = vacancyId
                                it[JobApplications.candidateId] = candidateId
                                it[JobApplications.resumeId] = resumeId
                                it[JobApplications.status] = "sent"
                                it[JobApplications.message] = null
                                it[JobApplications.initiatorRole] = "employer"
                                it[JobApplications.createdAt] = Instant.now()
                            }
                        }

                        // 8. Возврат результата
                        RespondToResumeResult.Ok(chatId.toString())
                    }

                    when (result) {
                        is RespondToResumeResult.Err -> {
                            call.respondError(result.code, result.message)
                            return@post
                        }
                        is RespondToResumeResult.Ok -> {
                            call.respond(HttpStatusCode.Created, mapOf("chatId" to result.chatId))
                        }
                    }
                }
            }
        }
    }
}
