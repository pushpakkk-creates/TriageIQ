
# BUILD STAGE
FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /app

COPY pom.xml .
COPY src ./src

RUN mvn clean package -DskipTests

# RUNTIME STAGE
FROM eclipse-temurin:21-jre

WORKDIR /app

COPY --from=build /app/target/*.jar TriageIQ.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "TriageIQ.jar"]
