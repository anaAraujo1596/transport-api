FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

# Se copia primero el pom para aprovechar la cache de dependencias entre builds.
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
RUN mvn -B -q clean package -DskipTests


FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S spring && adduser -S spring -G spring
COPY --from=build /build/target/assignment-service.jar app.jar

# Directorio de adjuntos. Se monta como volumen en el compose: si vive solo dentro del
# contenedor, los archivos desaparecen con cada despliegue.
RUN mkdir -p /app/data/attachments && chown -R spring:spring /app
USER spring

ENV SERVER_PORT=8083 \
    SPRING_PROFILES_ACTIVE=docker \
    ATTACHMENTS_DIR=/app/data/attachments \
    JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+UseContainerSupport"

EXPOSE 8083

HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD wget -q --spider http://localhost:${SERVER_PORT}/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
