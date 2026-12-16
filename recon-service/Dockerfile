# Stage 1: build the jar with Maven and Java 17
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
# Dependencies first, so Docker can reuse this layer when only the code changes
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests

# Stage 2: a small image with only the Java runtime and the jar
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
# Run as an unprivileged user, not root (numeric so Kubernetes can verify it)
USER 10001
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]
