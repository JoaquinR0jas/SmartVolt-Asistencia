# Etapa 1: compilar con JDK 17 y el wrapper incluido.
# El contexto de build es la raiz del repositorio, para que funcione igual en
# Docker Compose, Render y Railway. El backend solo sincroniza perfiles
# saneados, marcas y solicitudes: no recibe claves ni tokens.
FROM eclipse-temurin:17-jdk-alpine AS build

WORKDIR /workspace

# Primero los archivos de Gradle para aprovechar la cache de capas
COPY backend/gradlew backend/gradlew.bat backend/settings.gradle.kts backend/build.gradle.kts ./
COPY backend/gradle ./gradle
# Normaliza el final de linea por si el checkout de Windows trae CRLF.
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew && ./gradlew --no-daemon dependencies

# Despues el codigo fuente
COPY backend/src ./src
RUN ./gradlew --no-daemon bootJar

# Etapa 2: solo el JRE y el jar ejecutable
FROM eclipse-temurin:17-jre-alpine

RUN addgroup -S smartvolt && adduser -S smartvolt -G smartvolt

WORKDIR /app
COPY --from=build /workspace/build/libs/smartvolt-api.jar app.jar

RUN mkdir -p /data && chown -R smartvolt:smartvolt /data /app
USER smartvolt

ENV SMARTVOLT_DB_PATH=/data/smartvolt.db
ENV FAENA_DEFAULT=FAENA-DEMO-01

VOLUME ["/data"]
EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
