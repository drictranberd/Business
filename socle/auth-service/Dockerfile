# Construction
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /build

# Les dependances sont resolues avant la copie des sources : tant que le pom ne change pas,
# cette couche est reutilisee et la reconstruction ne retelecharge rien.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B dependency:go-offline

COPY src/ src/
RUN ./mvnw -B clean package -DskipTests

# Execution
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# L'application ne tourne pas en root : une faille dans le processus ne donne pas
# les pleins pouvoirs sur le conteneur.
RUN addgroup -S socle && adduser -S socle -G socle
COPY --from=build /build/target/*.jar app.jar
RUN chown socle:socle app.jar
USER socle

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=3s --start-period=40s --retries=3 \
    CMD wget -q --spider http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
