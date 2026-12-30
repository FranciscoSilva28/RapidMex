# app-principal de RapidMex. Antes de construir la imagen: ./gradlew :app-principal:bootJar
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY build/libs/app-principal.jar app.jar
# Usuario sin privilegios (la imagen base ya trae "ubuntu", UID 1000)
USER ubuntu
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-jar", "app.jar"]
