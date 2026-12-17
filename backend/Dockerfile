# ==============================================================================
# Stage 1: Build any Spring Boot microservice JAR (parameterized by MODULE_NAME)
# ==============================================================================
FROM maven:3.9-eclipse-temurin-21 AS builder

ARG MODULE_NAME
WORKDIR /workspace

# 1) Copy pom.xml first to leverage Docker layer caching for Maven dependencies
COPY ${MODULE_NAME}/pom.xml ./pom.xml
RUN mvn -B -q dependency:go-offline || true

# 2) Copy source code and package executable Spring Boot JAR
COPY ${MODULE_NAME}/src ./src
RUN mvn -B package -DskipTests \
    && JAR_FILE=$(ls target/*.jar | grep -v 'plain\.jar$' | head -n 1) \
    && cp "$JAR_FILE" /workspace/app.jar

# ==============================================================================
# Stage 2: Lightweight JRE runtime image for Spring Boot microservices
# ==============================================================================
FROM eclipse-temurin:21-jre-alpine AS runtime

# Run as a non-root user for container security best practice
RUN addgroup -S appgroup && adduser -S appuser -G appgroup

WORKDIR /app
COPY --from=builder --chown=appuser:appgroup /workspace/app.jar /app/app.jar
USER appuser

ENTRYPOINT ["java", "-jar", "/app/app.jar"]

# ==============================================================================
# Stage 3: One-shot Flyway Oracle migration runner (same versions as local dev)
# ==============================================================================
FROM maven:3.9-eclipse-temurin-21 AS db-migrate

WORKDIR /workspace

# Pre-download flyway-maven-plugin, flyway-database-oracle, and ojdbc11 at build time
COPY db-migration/pom.xml ./pom.xml
RUN mvn -B dependency:resolve-plugins

# Copy SQL migration scripts
COPY db-migration/src ./src

ENTRYPOINT ["sh", "-c", "exec mvn -B -f /workspace/pom.xml \"-Dflyway.url=${SPRING_DATASOURCE_URL}\" \"-Dflyway.user=${SPRING_DATASOURCE_USERNAME}\" \"-Dflyway.password=${SPRING_DATASOURCE_PASSWORD}\" flyway:migrate"]