package app.db

import org.jetbrains.exposed.dao.id.UUIDTable
import org.jetbrains.exposed.sql.javatime.timestamp
import java.time.Instant

object Users : UUIDTable("users") {
    val email = varchar("email", 255).uniqueIndex()
    val password = text("password")
    val role = varchar("role", 50) // "employer" or "candidate"
    val fullName = text("full_name").nullable() // for candidate
    val companyName = text("company_name").nullable() // for employer
    val about = text("about").nullable() // optional
    val contacts = text("contacts").nullable() // optional
    val createdAt = timestamp("created_at").default(Instant.now())
}

object Tokens : UUIDTable("tokens") {
    val userId = reference("user_id", Users, onDelete = org.jetbrains.exposed.sql.ReferenceOption.CASCADE)
    val token = text("token").uniqueIndex()
    val createdAt = timestamp("created_at").default(Instant.now())
}

object Vacancies : UUIDTable("vacancies") {
    val employerId = reference("employer_id", Users, onDelete = org.jetbrains.exposed.sql.ReferenceOption.CASCADE)
    val title = text("title")
    val description = text("description")
    val location = text("location").nullable()
    val salaryFrom = integer("salary_from").nullable()
    val salaryTo = integer("salary_to").nullable()
    val createdAt = timestamp("created_at").default(Instant.now())
}

object Resumes : UUIDTable("resumes") {
    val candidateId = reference("candidate_id", Users, onDelete = org.jetbrains.exposed.sql.ReferenceOption.CASCADE)
    val fullName = text("full_name")
    val position = text("position")
    val skills = text("skills")
    val experience = text("experience")
    val education = text("education")
    val contacts = text("contacts")
    val updatedAt = timestamp("updated_at").default(Instant.now())
}

object JobApplications : UUIDTable("applications") {
    val vacancyId = reference("vacancy_id", Vacancies, onDelete = org.jetbrains.exposed.sql.ReferenceOption.CASCADE)
    val candidateId = reference("candidate_id", Users, onDelete = org.jetbrains.exposed.sql.ReferenceOption.CASCADE)
    val resumeId = reference("resume_id", Resumes, onDelete = org.jetbrains.exposed.sql.ReferenceOption.SET_NULL).nullable()
    val status = varchar("status", 50) // "sent", "in_review", "accepted", "rejected"
    val message = text("message").nullable()
    val initiatorRole = varchar("initiator_role", 50).nullable() // "candidate" or "employer"; null = legacy = "candidate"
    val createdAt = timestamp("created_at").default(Instant.now())
}

object Chats : UUIDTable("chats") {
    val vacancyId = reference("vacancy_id", Vacancies, onDelete = org.jetbrains.exposed.sql.ReferenceOption.CASCADE)
    val employerId = reference("employer_id", Users, onDelete = org.jetbrains.exposed.sql.ReferenceOption.CASCADE)
    val candidateId = reference("candidate_id", Users, onDelete = org.jetbrains.exposed.sql.ReferenceOption.CASCADE)
    val createdAt = timestamp("created_at").default(Instant.now())
}

object Messages : UUIDTable("messages") {
    val chatId = reference("chat_id", Chats, onDelete = org.jetbrains.exposed.sql.ReferenceOption.CASCADE)
    val senderId = reference("sender_id", Users, onDelete = org.jetbrains.exposed.sql.ReferenceOption.CASCADE)
    val text = text("text")
    val createdAt = timestamp("created_at").default(Instant.now())
}
