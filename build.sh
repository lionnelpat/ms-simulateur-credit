#!/bin/bash

# Script de build pour le projet Simulateur Credit (CBAO Credit As A Service)

set -e  # Arrête le script dès qu'une commande échoue

APP_NAME="ms-simulateur"
BUILD_DIR="target"

# Vérification de l'argument
ENV="$1"

if [ -z "$ENV" ]; then
  echo "❌ Aucun environnement spécifié. Usage : ./build.sh [dev|staging|prod]"
  exit 1
fi

case "$ENV" in
  dev)
    BUILD_MSG="DEV (avec tests)"
    MVN_CMD="./mvnw clean test package -Denv=dev"
    ;;
  staging)
    BUILD_MSG="STAGING (avec tests)"
    MVN_CMD="./mvnw clean package -DskipTests -Denv=staging"
    ;;
  prod)
    BUILD_MSG="PROD (avec tests)"
    MVN_CMD="./mvnw clean package -DskipTests -Denv=prod"
    ;;
  *)
    echo "❌ Environnement invalide : '$ENV'. Utilisez : dev, staging ou prod"
    exit 1
    ;;
esac

echo "=============================="
echo "🚀 Build du projet $APP_NAME en profil $BUILD_MSG"
echo "=============================="

# Étape 1 : Build Maven
$MVN_CMD

# Étape 2 : Recherche du fichier .jar
ARTIFACT=$(find "$BUILD_DIR" -maxdepth 1 -type f -name "*.jar" | head -n 1)

if [ -z "$ARTIFACT" ]; then
  echo "❌ Aucun fichier .jar trouvé dans $BUILD_DIR"
  exit 1
fi

# Étape 3 : Construction du nom avec timestamp
TIMESTAMP=$(date +"%Y%m%d-%H%M%S")
EXTENSION="${ARTIFACT##*.}"
RENAMED_FILE="${APP_NAME}-${ENV}-${TIMESTAMP}.${EXTENSION}"

# Étape 4 : Copie et renommage
cp "$ARTIFACT" "$BUILD_DIR/$RENAMED_FILE"

echo "✅ Build terminé. Fichier généré : $BUILD_DIR/$RENAMED_FILE"
