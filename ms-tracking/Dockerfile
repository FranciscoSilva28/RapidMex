# ms-tracking de RapidMex. Antes de construir la imagen: ./gradlew :ms-tracking:bootJar
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY build/libs/ms-tracking.jar app.jar
USER ubuntu
EXPOSE 8081
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-jar", "app.jar"]
