# ms-recomendaciones de RapidMex. Antes de construir la imagen: ./gradlew :ms-recomendaciones:bootJar
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY build/libs/ms-recomendaciones.jar app.jar
USER ubuntu
EXPOSE 8082
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-jar", "app.jar"]
