FROM maven:3.9.11-eclipse-temurin-17 AS build

WORKDIR /workspace

COPY pom.xml ./
RUN mvn --batch-mode --no-transfer-progress dependency:go-offline

COPY src ./src
RUN mvn --batch-mode --no-transfer-progress -DskipTests package

FROM eclipse-temurin:17-jre-jammy

RUN groupadd --system app && useradd --system --gid app app

WORKDIR /app

COPY --from=build --chown=app:app /workspace/target/code-organizer-*.jar app.jar
RUN mkdir -p /app/uploads/profile-pics /app/logs && chown -R app:app /app/uploads /app/logs

USER app

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
