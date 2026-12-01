FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q dependency:go-offline
COPY src src
RUN mvn -q package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/card-game-1.0.0.jar app.jar
COPY config.yml .
EXPOSE 8080 8081
CMD ["java", "-jar", "app.jar", "server", "config.yml"]
