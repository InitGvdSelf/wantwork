package app

import app.auth.configureAuth
import app.db.DatabaseFactory
import app.routes.*
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.cio.*
import io.ktor.server.engine.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.cors.routing.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json

fun main() {
    embeddedServer(CIO, port = 8080, host = "0.0.0.0", module = Application::module)
        .start(wait = true)
}

fun Application.module() {
    // Initialize database
    DatabaseFactory.init()
    
    // Configure serialization
    install(ContentNegotiation) {
        json(Json {
            ignoreUnknownKeys = true
            isLenient = true
            encodeDefaults = true
        })
    }
    
    // Configure CORS
    install(CORS) {
        allowMethod(HttpMethod.Options)
        allowMethod(HttpMethod.Get)
        allowMethod(HttpMethod.Post)
        allowMethod(HttpMethod.Put)
        allowMethod(HttpMethod.Delete)
        allowHeader(HttpHeaders.Authorization)
        allowHeader(HttpHeaders.ContentType)
        allowCredentials = true
        allowHost("10.0.2.2", schemes = listOf("http"))
        allowHost("localhost", schemes = listOf("http"))
        anyHost() // For development
    }
    
    // Configure authentication
    configureAuth()
    
    // Configure routes
    configureHealthRouting()
    configureAuthRouting()
    configureProfileRouting()
    configureVacancyRouting()
    configureResumeRouting()
    configureApplicationRouting()
    configureChatRouting()
}
