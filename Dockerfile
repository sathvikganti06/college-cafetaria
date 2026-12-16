
FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /app

COPY . .

RUN mvn clean package -DskipTests

FROM tomcat:9.0-jdk17-temurin

COPY --from=build /app/target/college-cafetaria-1.0.0.war /usr/local/tomcat/webapps/college-cafetaria.war

EXPOSE 8080
