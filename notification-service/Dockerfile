FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /src
COPY pom.xml .
COPY wallet-service/pom.xml wallet-service/
COPY notification-service/pom.xml notification-service/
COPY notification-service/src notification-service/src
RUN mvn -B -q -pl notification-service -am package -DskipTests

FROM eclipse-temurin:17-jre
COPY --from=build /src/notification-service/target/notification-service-0.1.0.jar /app.jar
ENTRYPOINT ["java","-jar","/app.jar"]
