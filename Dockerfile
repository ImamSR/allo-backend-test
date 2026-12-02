# Purpose: Multi-stage non-root Dockerfile for Split Bill API (:4110) | Caller: docker build, docker-compose.service.yml | Deps: eclipse-temurin:21 Alpine, mvnw | Public API: HTTP :4110 | Side Effects: Builds fat JAR and runs as non-root appuser

# Stage 1: Build
FROM eclipse-temurin:21-jdk-alpine AS builder
WORKDIR /app

COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw dependency:go-offline -q

COPY src/ src/
RUN ./mvnw package -DskipTests -q

# Stage 2: Hardened non-root runtime
FROM eclipse-temurin:21-jre-alpine AS runtime
WORKDIR /app

RUN addgroup -S appgroup && adduser -S appuser -G appgroup
COPY --from=builder /app/target/*.jar app.jar
RUN chown appuser:appgroup app.jar

USER appuser
EXPOSE 4110
ENTRYPOINT ["java", "-jar", "app.jar"]
