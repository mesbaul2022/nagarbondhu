# Stage 1: Build executable Spring Boot JAR with cached Maven dependencies
FROM maven:3.9-eclipse-temurin-21-alpine AS builder
WORKDIR /build

COPY pom.xml .
RUN mvn -B dependency:go-offline

COPY src ./src
RUN mvn -B clean package -DskipTests

# Stage 2: Minimal non-root JRE runtime image
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S nagarbondhu && adduser -S nagarbondhu -G nagarbondhu

WORKDIR /app
RUN mkdir -p /app/uploads && chown -R nagarbondhu:nagarbondhu /app

COPY --from=builder --chown=nagarbondhu:nagarbondhu /build/target/*.jar /app/app.jar

ENV PORT=8080
EXPOSE 8080

USER nagarbondhu

HEALTHCHECK --interval=30s --timeout=5s --start-period=45s --retries=3 \
  CMD wget -q --spider http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
