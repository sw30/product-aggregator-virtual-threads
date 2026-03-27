# Stage 1: Build
FROM maven:3.9.6-eclipse-temurin-21-alpine AS build
WORKDIR /app

# Copy pom.xml and download dependencies (cache layer)
COPY pom.xml .
RUN mvn dependency:go-offline -B

# Copy source and build
COPY src ./src
RUN mvn clean package -DskipTests

# Stage 2: Runtime
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Non-root user for security
RUN addgroup -S spring && adduser -S spring -G spring
USER spring:spring

COPY --from=build /app/target/product-aggregator-0.0.1-SNAPSHOT.jar app.jar

# Spring Boot default port
EXPOSE 8080

# Run with virtual threads support (already enabled in application.yml)
ENTRYPOINT ["java", "-jar", "app.jar"]
