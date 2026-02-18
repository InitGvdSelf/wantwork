# Multi-stage build for Ktor application

# Stage 1: Build
FROM gradle:8.11-jdk17 AS build
WORKDIR /app

# Copy Gradle files
COPY build.gradle.kts settings.gradle.kts gradle.properties ./
COPY gradle ./gradle

# Download dependencies (cached layer)
RUN gradle dependencies --no-daemon || true

# Copy source code
COPY src ./src

# Build the application using installDist
RUN gradle --no-daemon clean installDist -x test

# Stage 2: Run
FROM eclipse-temurin:17-jre-jammy
WORKDIR /app

# Install curl for healthcheck
RUN apt-get update && apt-get install -y curl && rm -rf /var/lib/apt/lists/*

# Copy the installDist output
COPY --from=build /app/build/install/ /app/install/

# Expose port
EXPOSE 8080

# Run the application
CMD ["sh", "-lc", "APP=$(ls -1 /app/install | head -n 1) && /app/install/$APP/bin/$APP"]
