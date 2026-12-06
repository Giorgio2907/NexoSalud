# RNF24: imagen del servidor para el entorno de prueba en la nube (Render).
# La plataforma termina el TLS (HTTPS) y reenvía al puerto que indica la variable PORT.

# Etapa 1: compila el JAR con todas sus dependencias, con el mismo Gradle del proyecto
FROM eclipse-temurin:21-jdk AS compilacion
WORKDIR /app
COPY . .
# Si el repositorio se clonó en Windows, gradlew puede traer finales de línea CRLF
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew && ./gradlew buildFatJar --no-daemon

# Etapa 2: solo lo necesario para ejecutar, sin el JDK ni el código fuente
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=compilacion /app/build/libs/*-all.jar servidor.jar
# SQLite guarda su archivo en data/. En el plan gratuito este disco no es permanente.
RUN mkdir -p data && useradd --system --no-create-home nexo && chown nexo data
USER nexo
EXPOSE 8080
CMD ["java", "-jar", "servidor.jar"]
