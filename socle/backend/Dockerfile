# Contexte de construction : ce dossier.
#   docker build --secret id=maven_settings,src=$HOME/.m2/settings.xml -t mon-api:local .
#
# auth-lib vient du registre, elle n'est plus compilee ici. La recuperer demande un jeton :
# il est passe en secret de construction, jamais en argument, sinon il resterait lisible
# dans l'historique des couches de l'image.

# Construction
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /build

COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw

# Les dependances sont resolues avant la copie des sources : tant que le pom ne change pas,
# cette couche est reutilisee et la reconstruction ne retelecharge rien.
RUN --mount=type=secret,id=maven_settings,target=/root/.m2/settings.xml \
    ./mvnw -B dependency:go-offline

COPY src/ src/
RUN --mount=type=secret,id=maven_settings,target=/root/.m2/settings.xml \
    ./mvnw -B clean package -DskipTests

# Execution
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# L'application ne tourne pas en root : une faille dans le processus ne donne pas
# les pleins pouvoirs sur le conteneur.
RUN addgroup -S socle && adduser -S socle -G socle
COPY --from=build /build/target/*.jar app.jar
RUN chown socle:socle app.jar
USER socle

EXPOSE 8081

HEALTHCHECK --interval=30s --timeout=3s --start-period=40s --retries=3 \
    CMD wget -q --spider http://localhost:8081/actuator/health || exit 1

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
