# ==============================================================================
# Stage 1: Build any Spring Boot microservice JAR (parameterized by MODULE_NAME)
# ==============================================================================
FROM maven:3.9-eclipse-temurin-21 AS builder

ARG MODULE_NAME
WORKDIR /workspace

# 1) Copy pom.xml first to leverage Docker layer caching for Maven dependencies
COPY ${MODULE_NAME}/pom.xml ./pom.xml
RUN mvn -B -q dependency:go-offline || true

# 2) Copy source code (including per-service Flyway migrations) and package JAR
COPY ${MODULE_NAME}/src ./src
RUN mvn -B package -DskipTests \
    && JAR_FILE=$(ls target/*.jar | grep -v 'plain\.jar$' | head -n 1) \
    && cp "$JAR_FILE" /workspace/app.jar

# ==============================================================================
# Stage 2: Lightweight JRE runtime image for Spring Boot microservices
# Each DB-backed service runs its own Flyway migrations automatically on boot.
# ==============================================================================
FROM eclipse-temurin:21-jre-alpine AS runtime

# Run as a non-root user for container security best practice
RUN addgroup -S appgroup && adduser -S appuser -G appgroup

WORKDIR /app
COPY --from=builder --chown=appuser:appgroup /workspace/app.jar /app/app.jar
USER appuser

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
