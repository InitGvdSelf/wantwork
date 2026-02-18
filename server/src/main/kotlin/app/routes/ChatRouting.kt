package app.routes

import app.auth.requireUser
import app.auth.respondError
import app.db.Chats
import app.db.JobApplications
import app.db.Messages
import app.db.Users
import app.db.Vacancies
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
import org.jetbrains.exposed.sql.JoinType
import java.time.Instant
import java.util.UUID

fun Application.configureChatRouting() {
    routing {
        route("/chats") {
            authenticate("auth-bearer") {
                get("/my") {
                    val user = call.requireUser()
                    val userId = UUID.fromString(user.id)
                    
                    val chats = transaction {
                        Chats.join(Vacancies, JoinType.INNER, Chats.vacancyId, Vacancies.id)
                            .join(Users, JoinType.INNER, Chats.employerId, Users.id)
                            .slice(
                                Chats.id,
                                Chats.vacancyId,
                                Chats.employerId,
                                Chats.candidateId,
                                Chats.createdAt,
                                Vacancies.title,
                                Users.companyName
                            )
                            .select {
                                ((Chats.employerId eq userId) or (Chats.candidateId eq userId))
                            }
                            .orderBy(Chats.createdAt to SortOrder.DESC)
                            .map { row ->
                                val chatId = row[Chats.id]
                                // Get last message for this chat
                                val lastMessage = Messages.select { Messages.chatId eq chatId }
                                    .orderBy(Messages.createdAt to SortOrder.DESC)
                                    .limit(1)
                                    .map { it[Messages.text] }
                                    .firstOrNull()
                                
                                ChatDto(
                                    id = chatId.toString(),
                                    vacancyId = row[Chats.vacancyId].toString(),
                                    vacancyTitle = row[Vacancies.title],
                                    companyName = row[Users.companyName] ?: "Unknown Company",
                                    employerId = row[Chats.employerId].toString(),
                                    candidateId = row[Chats.candidateId].toString(),
                                    lastMessageText = lastMessage,
                                    createdAt = row[Chats.createdAt].toString()
                                )
                            }
                    }
                    call.respond(chats)
                }
                
                get("/{chatId}/messages") {
                    val user = call.requireUser()
                    val userId = UUID.fromString(user.id)
                    val chatId = call.parameters["chatId"] ?: run {
                        call.respondError(HttpStatusCode.BadRequest, "Missing chat ID")
                        return@get
                    }
                    
                    val chat = transaction {
                        Chats.select { Chats.id eq UUID.fromString(chatId) }
                            .firstOrNull()
                    }
                    
                    if (chat == null) {
                        call.respondError(HttpStatusCode.NotFound, "Chat not found")
                        return@get
                    }
                    
                    if (chat[Chats.employerId].value != userId && chat[Chats.candidateId].value != userId) {
                        call.respondError(HttpStatusCode.Forbidden, "You are not a participant of this chat")
                        return@get
                    }
                    
                    val messages = transaction {
                        Messages.select { Messages.chatId eq UUID.fromString(chatId) }
                            .orderBy(Messages.createdAt to SortOrder.ASC)
                            .map {
                                MessageDto(
                                    id = it[Messages.id].toString(),
                                    chatId = it[Messages.chatId].toString(),
                                    senderId = it[Messages.senderId].toString(),
                                    text = it[Messages.text],
                                    createdAt = it[Messages.createdAt].toString()
                                )
                            }
                    }
                    call.respond(messages)
                }
                
                post("/{chatId}/messages/send") {
                    val user = call.requireUser()
                    val userId = UUID.fromString(user.id)
                    val chatId = call.parameters["chatId"] ?: run {
                        call.respondError(HttpStatusCode.BadRequest, "Missing chat ID")
                        return@post
                    }
                    
                    val request = call.receive<SendMessageRequest>()
                    
                    if (request.text.isBlank()) {
                        call.respondError(HttpStatusCode.BadRequest, "Message text cannot be empty")
                        return@post
                    }
                    
                    val chat = transaction {
                        Chats.select { Chats.id eq UUID.fromString(chatId) }
                            .firstOrNull()
                    }
                    
                    if (chat == null) {
                        call.respondError(HttpStatusCode.NotFound, "Chat not found")
                        return@post
                    }
                    
                    if (chat[Chats.employerId].value != userId && chat[Chats.candidateId].value != userId) {
                        call.respondError(HttpStatusCode.Forbidden, "You are not a participant of this chat")
                        return@post
                    }
                    
                    val chatIdEntityId = chat[Chats.id]
                    val senderIdEntityId = transaction {
                        Users.select { Users.id eq userId }
                            .single()[Users.id]
                    }
                    
                    val messageId = transaction {
                        Messages.insert {
                            it[id] = UUID.randomUUID()
                            it[Messages.chatId] = chatIdEntityId
                            it[Messages.senderId] = senderIdEntityId
                            it[text] = request.text
                            it[createdAt] = Instant.now()
                        }[Messages.id]
                    }
                    
                    val message = transaction {
                        Messages.select { Messages.id eq messageId }
                            .map {
                                MessageDto(
                                    id = it[Messages.id].toString(),
                                    chatId = it[Messages.chatId].toString(),
                                    senderId = it[Messages.senderId].toString(),
                                    text = it[Messages.text],
                                    createdAt = it[Messages.createdAt].toString()
                                )
                            }
                            .first()
                    }
                    
                    call.respond(HttpStatusCode.Created, message)
                }

                get("/{chatId}/application") {
                    val user = call.requireUser()
                    val userId = UUID.fromString(user.id)
                    val chatIdParam = call.parameters["chatId"] ?: run {
                        call.respondError(HttpStatusCode.BadRequest, "Missing chat ID")
                        return@get
                    }
                    val chatUuid = runCatching { UUID.fromString(chatIdParam) }.getOrNull() ?: run {
                        call.respondError(HttpStatusCode.BadRequest, "Invalid chat ID")
                        return@get
                    }
                    val chat = transaction {
                        Chats.select { Chats.id eq chatUuid }.firstOrNull()
                    }
                    if (chat == null) {
                        call.respondError(HttpStatusCode.NotFound, "Chat not found")
                        return@get
                    }
                    if (chat[Chats.employerId].value != userId && chat[Chats.candidateId].value != userId) {
                        call.respondError(HttpStatusCode.Forbidden, "You are not a participant of this chat")
                        return@get
                    }
                    val vacancyId = chat[Chats.vacancyId].value
                    val candidateId = chat[Chats.candidateId].value
                    val application = transaction {
                        JobApplications.select {
                            (JobApplications.vacancyId eq vacancyId) and (JobApplications.candidateId eq candidateId)
                        }.orderBy(JobApplications.createdAt to SortOrder.DESC).limit(1).firstOrNull()
                    }
                    if (application == null) {
                        call.respondError(HttpStatusCode.NotFound, "Application not found for this chat")
                        return@get
                    }
                    val dto = JobApplicationDto(
                        id = application[JobApplications.id].toString(),
                        vacancyId = application[JobApplications.vacancyId].toString(),
                        candidateId = application[JobApplications.candidateId].toString(),
                        resumeId = application[JobApplications.resumeId]?.toString(),
                        status = application[JobApplications.status],
                        message = application[JobApplications.message],
                        createdAt = application[JobApplications.createdAt].toString(),
                        chatId = chatIdParam,
                        initiatorRole = application[JobApplications.initiatorRole] ?: "candidate"
                    )
                    call.respond(dto)
                }

                put("/{chatId}/application/status") {
                    val user = call.requireUser()
                    val userId = UUID.fromString(user.id)
                    val chatIdParam = call.parameters["chatId"] ?: run {
                        call.respondError(HttpStatusCode.BadRequest, "Missing chat ID")
                        return@put
                    }
                    val chatUuid = runCatching { UUID.fromString(chatIdParam) }.getOrNull() ?: run {
                        call.respondError(HttpStatusCode.BadRequest, "Invalid chat ID")
                        return@put
                    }
                    val request = call.receive<UpdateApplicationStatusRequest>()
                    if (request.status !in listOf("sent", "in_review", "accepted", "rejected")) {
                        call.respondError(HttpStatusCode.BadRequest, "Invalid status. Must be: sent, in_review, accepted, or rejected")
                        return@put
                    }
                    val chat = transaction {
                        Chats.select { Chats.id eq chatUuid }.firstOrNull()
                    }
                    if (chat == null) {
                        call.respondError(HttpStatusCode.NotFound, "Chat not found")
                        return@put
                    }
                    if (chat[Chats.employerId].value != userId && chat[Chats.candidateId].value != userId) {
                        call.respondError(HttpStatusCode.Forbidden, "You are not a participant of this chat")
                        return@put
                    }
                    val vacancyId = chat[Chats.vacancyId].value
                    val candidateId = chat[Chats.candidateId].value
                    val employerId = chat[Chats.employerId].value
                    val applicationRow = transaction {
                        JobApplications.select {
                            (JobApplications.vacancyId eq vacancyId) and (JobApplications.candidateId eq candidateId)
                        }.orderBy(JobApplications.createdAt to SortOrder.DESC).limit(1).firstOrNull()
                    }
                    if (applicationRow == null) {
                        call.respondError(HttpStatusCode.NotFound, "Application not found for this chat")
                        return@put
                    }
                    val initiatorRole = applicationRow[JobApplications.initiatorRole] ?: "candidate"
                    val applicationId = applicationRow[JobApplications.id].value
                    val canChange = when (initiatorRole) {
                        "candidate" -> userId == employerId
                        "employer" -> userId == candidateId
                        else -> userId == employerId
                    }
                    if (!canChange) {
                        call.respondError(HttpStatusCode.Forbidden, "Only the receiving party can change application status")
                        return@put
                    }
                    transaction {
                        JobApplications.update({ JobApplications.id eq applicationId }) {
                            it[JobApplications.status] = request.status
                        }
                        val statusLabel = when (request.status) {
                            "sent" -> "отправлен"
                            "in_review" -> "на рассмотрении"
                            "accepted" -> "принят"
                            "rejected" -> "отклонён"
                            else -> request.status
                        }
                        Messages.insert {
                            it[id] = UUID.randomUUID()
                            it[Messages.chatId] = chatUuid
                            it[Messages.senderId] = userId
                            it[text] = "Статус отклика изменён: $statusLabel"
                            it[createdAt] = Instant.now()
                        }
                    }
                    val updated = transaction {
                        val app = JobApplications.select { JobApplications.id eq applicationId }.first()
                        JobApplicationDto(
                            id = app[JobApplications.id].toString(),
                            vacancyId = app[JobApplications.vacancyId].toString(),
                            candidateId = app[JobApplications.candidateId].toString(),
                            resumeId = app[JobApplications.resumeId]?.toString(),
                            status = app[JobApplications.status],
                            message = app[JobApplications.message],
                            createdAt = app[JobApplications.createdAt].toString(),
                            chatId = chatIdParam,
                            initiatorRole = app[JobApplications.initiatorRole] ?: "candidate"
                        )
                    }
                    call.respond(updated)
                }
            }
        }
    }
}
