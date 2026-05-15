# ==============================================================
# Dockerfile — ms-simulateur-credit
# Build multi-stage :
#   Stage 1 (builder) : compilation Maven + packaging du JAR
#   Stage 2 (runtime) : image légère JRE 21 pour l'exécution
# ==============================================================

# ── Stage 1 : Build ───────────────────────────────────────────
FROM eclipse-temurin:21-jdk-alpine AS builder

WORKDIR /build

# Copier d'abord le pom.xml seul pour profiter du cache Docker
# Les dépendances Maven ne sont re-téléchargées que si le pom change
COPY pom.xml .
COPY .mvn/ .mvn/
COPY mvnw .

RUN chmod +x mvnw

# Télécharger les dépendances sans compiler le code source
RUN ./mvnw dependency:go-offline -q

# Copier le code source et compiler
COPY src/ src/

RUN ./mvnw clean package -DskipTests -q

# ── Stage 2 : Runtime ─────────────────────────────────────────
FROM eclipse-temurin:21-jre-alpine AS runtime

# Métadonnées de l'image
LABEL maintainer="CBAO Groupe — DigiCred"
LABEL application="ms-simulateur-credit"

# Créer un utilisateur non-root pour la sécurité
RUN addgroup -S digicred && adduser -S digicred -G digicred

WORKDIR /app

# Copier uniquement le JAR depuis le stage builder
COPY --from=builder /build/target/*.jar app.jar

# Donner les droits à l'utilisateur non-root
RUN chown digicred:digicred app.jar

USER digicred

# Port exposé par le microservice
EXPOSE 8081

# Variables d'environnement par défaut (surchargées dans docker-compose)
ENV SPRING_PROFILES_ACTIVE=docker
ENV JAVA_OPTS="-Xms256m -Xmx512m"

# Healthcheck — vérifie que l'actuator répond
HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
    CMD wget -qO- http://localhost:8081/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]