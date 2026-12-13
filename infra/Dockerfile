# Общий Dockerfile для Java-модулей: discovery / gateway / core-service.
# Контекст сборки — корень репозитория (нужен parent pom).
#   docker build -f infra/Dockerfile --build-arg MODULE=gateway .

FROM maven:3.9-eclipse-temurin-21 AS build
ARG MODULE
WORKDIR /src

COPY pom.xml ./
COPY discovery/pom.xml discovery/
COPY gateway/pom.xml gateway/
COPY core-service/pom.xml core-service/
RUN mvn -B -q -pl ${MODULE} -am dependency:go-offline

COPY discovery/src discovery/src
COPY gateway/src gateway/src
COPY core-service/src core-service/src
RUN mvn -B -q -pl ${MODULE} -am package -DskipTests

FROM eclipse-temurin:21-jre
ARG MODULE
WORKDIR /app
COPY --from=build /src/${MODULE}/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
