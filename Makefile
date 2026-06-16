# ==============================================================
# Makefile — ms-simulateur-credit
# CBAO Groupe — DigiCred
# ==============================================================
# Usage : make <cible>
# Exemple : make infra-up   → démarre PostgreSQL + Redis + Adminer
#           make run         → lance le microservice (profil local)
#           make dev         → infra + microservice en une commande
# ==============================================================

# ── Variables ──────────────────────────────────────────────────
APP_NAME        := ms-simulateur-credit
DOCKER_COMPOSE  := docker compose
MAVEN           := ./mvnw
PROFILE         := default
JAR_PATH        := target/$(APP_NAME)-*.jar

# Couleurs terminal
RESET  := \033[0m
BOLD   := \033[1m
GREEN  := \033[32m
YELLOW := \033[33m
CYAN   := \033[36m
RED    := \033[31m

# ── Cible par défaut ───────────────────────────────────────────
.DEFAULT_GOAL := help

.PHONY: help \
        infra-up infra-down infra-stop infra-restart infra-status infra-logs \
        build run run-staging dev test clean logs \
        docker-build docker-up docker-down docker-logs docker-rebuild \
        db-logs redis-logs consul-logs consul-push consul-ui check-java

# ── Vérification Java 21 ───────────────────────────────────────
JAVA_VERSION := $(shell java -version 2>&1 | awk -F[\"\.] '/version/ {print $$2}')
REQUIRED_JAVA := 21

# ==============================================================
# VÉRIFICATIONS PRÉREQUIS
# ==============================================================

## Vérifie que Java 21 est actif
check-java:
	@JAVA_VER=$$(java -version 2>&1 | awk -F[\"\.] '/version/ {print $$2}'); \
	if [ "$$JAVA_VER" != "$(REQUIRED_JAVA)" ]; then \
		echo "$(RED)✖ Java $(REQUIRED_JAVA) requis — version détectée : $$JAVA_VER$(RESET)"; \
		echo ""; \
		echo "  Correction rapide :"; \
		echo "    macOS (Homebrew) : brew install openjdk@21"; \
		echo "                       export JAVA_HOME=\$$(brew --prefix openjdk@21)"; \
		echo "                       export PATH=\$$JAVA_HOME/bin:\$$PATH"; \
		echo "    macOS (SDKMAN)   : sdk use java 21.0.3-tem"; \
		echo "    Ubuntu/Debian    : sudo apt install openjdk-21-jdk"; \
		echo "                       export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64"; \
		echo ""; \
		echo "  Puis relancez : make run"; \
		echo ""; \
		exit 1; \
	else \
		echo "$(GREEN)✔ Java $$JAVA_VER détecté$(RESET)"; \
	fi

# ==============================================================
# AIDE
# ==============================================================

help:
	@echo ""
	@echo "$(BOLD)$(CYAN)╔══════════════════════════════════════════════════╗$(RESET)"
	@echo "$(BOLD)$(CYAN)║        ms-simulateur-credit — Makefile           ║$(RESET)"
	@echo "$(BOLD)$(CYAN)╚══════════════════════════════════════════════════╝$(RESET)"
	@echo ""
	@echo "$(BOLD)Infrastructure Docker (infra seule) :$(RESET)"
	@echo "  $(GREEN)make infra-up$(RESET)        Démarre PostgreSQL 16 + Redis + Consul + Adminer"
	@echo "  $(GREEN)make infra-down$(RESET)      Arrête et supprime les conteneurs + volumes"
	@echo "  $(GREEN)make infra-stop$(RESET)      Arrête les conteneurs (sans supprimer)"
	@echo "  $(GREEN)make infra-restart$(RESET)   Redémarre les conteneurs"
	@echo "  $(GREEN)make infra-status$(RESET)    Affiche l'état des conteneurs"
	@echo "  $(GREEN)make infra-logs$(RESET)      Logs de toute l'infrastructure"
	@echo "  $(GREEN)make db-logs$(RESET)         Logs PostgreSQL uniquement"
	@echo "  $(GREEN)make redis-logs$(RESET)      Logs Redis uniquement"
	@echo "  $(GREEN)make consul-logs$(RESET)     Logs Consul uniquement"
	@echo "  $(GREEN)make consul-push$(RESET)     Pousse consul/ms-simulateur-credit.yml dans le KV"
	@echo "  $(GREEN)make consul-ui$(RESET)       Ouvre l'UI Consul dans le navigateur"
	@echo ""
	@echo "$(BOLD)Docker complet (infra + microservice) :$(RESET)"
	@echo "  $(GREEN)make docker-build$(RESET)    Build l'image Docker du microservice"
	@echo "  $(GREEN)make docker-up$(RESET)       Démarre toute la stack (infra + microservice)"
	@echo "  $(GREEN)make docker-down$(RESET)     Arrête toute la stack + supprime volumes"
	@echo "  $(GREEN)make docker-logs$(RESET)     Logs du microservice en temps réel"
	@echo "  $(GREEN)make docker-rebuild$(RESET)  Rebuild l'image + redémarre le microservice"
	@echo ""
	@echo "$(BOLD)Application locale (sans Docker) :$(RESET)"
	@echo "  $(GREEN)make build$(RESET)           Compile + package (sans tests)"
	@echo "  $(GREEN)make run$(RESET)             Lance le microservice (profil local)"
	@echo "  $(GREEN)make run-staging$(RESET)     Lance le microservice (profil staging)"
	@echo "  $(GREEN)make test$(RESET)            Lance les tests unitaires"
	@echo "  $(GREEN)make clean$(RESET)           Supprime les artefacts de build"
	@echo ""
	@echo "$(BOLD)Raccourcis :$(RESET)"
	@echo "  $(GREEN)make docker-up$(RESET)       Lance toute la stack en une commande (recommandé)"
	@echo "  $(GREEN)make dev$(RESET)             infra-up + run local en séquence"
	@echo ""
	@echo "$(BOLD)URLs utiles (après démarrage) :$(RESET)"
	@echo "  API           → http://localhost:8081/api/v1/simulations"
	@echo "  Actuator      → http://localhost:8081/actuator/health"
	@echo "  Adminer       → http://localhost:8090"
	@echo "  Consul UI     → http://localhost:8500/ui"
	@echo ""

# ==============================================================
# INFRASTRUCTURE DOCKER (infra seule — sans microservice)
# ==============================================================

## Démarre l'infrastructure (PostgreSQL + Redis + Adminer)
infra-up:
	@echo "$(CYAN)▶ Démarrage de l'infrastructure...$(RESET)"
	@$(DOCKER_COMPOSE) up -d --wait
	@echo "$(GREEN)✔ Infrastructure prête$(RESET)"
	@echo ""
	@echo "  PostgreSQL → localhost:5432  (user: digicred / db: digicred_sim)"
	@echo "  Redis      → localhost:6379"
	@echo "  Adminer    → http://localhost:8090"
	@echo ""

## Arrête et supprime les conteneurs + volumes (données perdues)
infra-down:
	@echo "$(YELLOW)▶ Arrêt et suppression des conteneurs + volumes...$(RESET)"
	@$(DOCKER_COMPOSE) down -v
	@echo "$(GREEN)✔ Infrastructure supprimée$(RESET)"

## Arrête les conteneurs sans supprimer les données
infra-stop:
	@echo "$(YELLOW)▶ Arrêt des conteneurs...$(RESET)"
	@$(DOCKER_COMPOSE) stop
	@echo "$(GREEN)✔ Conteneurs arrêtés$(RESET)"

## Redémarre les conteneurs
infra-restart:
	@echo "$(CYAN)▶ Redémarrage des conteneurs...$(RESET)"
	@$(DOCKER_COMPOSE) restart
	@echo "$(GREEN)✔ Conteneurs redémarrés$(RESET)"

## Affiche l'état des conteneurs
infra-status:
	@echo "$(CYAN)▶ État des conteneurs :$(RESET)"
	@$(DOCKER_COMPOSE) ps

## Logs de toute l'infrastructure (suivi en temps réel)
infra-logs:
	@$(DOCKER_COMPOSE) logs -f

## Logs PostgreSQL uniquement
db-logs:
	@$(DOCKER_COMPOSE) logs -f postgres

## Logs Redis uniquement
redis-logs:
	@$(DOCKER_COMPOSE) logs -f redis

## Logs Consul uniquement
consul-logs:
	@$(DOCKER_COMPOSE) logs -f consul

## Pousse (ou écrase) toutes les clés Consul depuis consul/
## Utile après modification des fichiers de config Consul
consul-push:
	@echo "$(CYAN)▶ Push de la configuration dans Consul...$(RESET)"
	@curl -sf -X PUT \
		--data-binary @consul/ms-simulateur-credit.yml \
		http://localhost:8500/v1/kv/config/ms-simulateur-credit/data > /dev/null
	@echo "  ✔ config/ms-simulateur-credit/data"
	@curl -sf -X PUT \
		--data-binary @consul/ms-simulateur-credit-dev.yml \
		"http://localhost:8500/v1/kv/config/ms-simulateur-credit,dev/data" > /dev/null
	@echo "  ✔ config/ms-simulateur-credit,dev/data"
	@curl -sf -X PUT \
		--data-binary @consul/ms-simulateur-credit-prod.yml \
		"http://localhost:8500/v1/kv/config/ms-simulateur-credit,prod/data" > /dev/null
	@echo "  ✔ config/ms-simulateur-credit,prod/data"
	@echo "$(GREEN)✔ Configuration mise à jour$(RESET)"
	@echo "  UI → http://localhost:8500/ui/dc1/kv/config"

## Ouvre l'UI Consul dans le navigateur
consul-ui:
	@open http://localhost:8500/ui/dc1/kv/config/ms-simulateur-credit/edit 2>/dev/null || \
		xdg-open http://localhost:8500/ui/dc1/kv/config/ms-simulateur-credit/edit 2>/dev/null || \
		echo "$(CYAN)UI Consul → http://localhost:8500/ui/dc1/kv$(RESET)"

# ==============================================================
# APPLICATION
# ==============================================================

## Compile et package le microservice (sans tests)
build: check-java
	@echo "$(CYAN)▶ Build du microservice...$(RESET)"
	@$(MAVEN) clean package -DskipTests -q
	@echo "$(GREEN)✔ Build terminé → $(JAR_PATH)$(RESET)"

## Lance le microservice en local (profil default)
run: check-java
	@echo "$(CYAN)▶ Démarrage de $(APP_NAME)...$(RESET)"
	@echo "  Profil   : local (application.yml)"
	@echo "  Port     : 8081"
	@echo "  Actuator : http://localhost:8081/actuator/health"
	@echo ""
	@$(MAVEN) spring-boot:run -Dspring-boot.run.profiles=$(PROFILE) -q

## Lance le microservice avec le profil staging
run-staging: check-java
	@echo "$(CYAN)▶ Démarrage de $(APP_NAME) [staging]...$(RESET)"
	@$(MAVEN) spring-boot:run -Dspring-boot.run.profiles=staging

## Lance les tests unitaires
test: check-java
	@echo "$(CYAN)▶ Exécution des tests...$(RESET)"
	@$(MAVEN) test -Dspring.profiles.active=test
	@echo "$(GREEN)✔ Tests terminés$(RESET)"

## Supprime les artefacts de build
clean:
	@echo "$(YELLOW)▶ Nettoyage du build...$(RESET)"
	@$(MAVEN) clean -q
	@echo "$(GREEN)✔ Build nettoyé$(RESET)"

## Logs du microservice (si lancé en arrière-plan via nohup)
logs:
	@tail -f /tmp/$(APP_NAME).log 2>/dev/null || \
		echo "$(RED)Aucun log trouvé. Lancez d'abord : nohup make run > /tmp/$(APP_NAME).log 2>&1 &$(RESET)"



package-staging: ## 📦 Packager l'application pour le staging
	@echo "$(GREEN)📦 Packaging de l'application pour le staging...$(NC)"
	@if [ -f ./build.sh ]; then \
		chmod +x ./build.sh; \
		./build.sh staging; \
	else \
		echo "$(RED)[ERREUR] Le fichier ./build.sh est introuvable.$(NC)"; \
		exit 1; \
	fi

package-prod: ## 📦 Packager l'application pour le staging
	@echo "$(GREEN)📦 Packaging de l'application pour la production...$(NC)"
	@if [ -f ./build.sh ]; then \
		chmod +x ./build.sh; \
		./build.sh prod; \
	else \
		echo "$(RED)[ERREUR] Le fichier ./build.sh est introuvable.$(NC)"; \
		exit 1; \
	fi

# ==============================================================
# DOCKER COMPLET (infra + microservice)
# ==============================================================

## Build l'image Docker du microservice
docker-build:
	@echo "$(CYAN)▶ Build de l'image Docker...$(RESET)"
	@$(DOCKER_COMPOSE) build ms-simulateur-credit
	@echo "$(GREEN)✔ Image construite$(RESET)"

## Démarre toute la stack : infra + microservice
docker-up:
	@echo "$(CYAN)▶ Démarrage de la stack complète...$(RESET)"
	@$(DOCKER_COMPOSE) up -d --build --wait
	@echo "$(GREEN)✔ Stack démarrée$(RESET)"
	@echo ""
	@echo "  Microservice → http://localhost:8081/api/v1/simulations"
	@echo "  Actuator     → http://localhost:8081/actuator/health"
	@echo "  Consul UI    → http://localhost:8500/ui"
	@echo "  Adminer      → http://localhost:8090"
	@echo "  PostgreSQL   → localhost:5432"
	@echo "  Redis        → localhost:6379"
	@echo ""

## Arrête toute la stack + supprime les volumes
docker-down:
	@echo "$(YELLOW)▶ Arrêt de la stack complète...$(RESET)"
	@$(DOCKER_COMPOSE) down -v
	@echo "$(GREEN)✔ Stack supprimée$(RESET)"

## Logs du microservice en temps réel
docker-logs:
	@$(DOCKER_COMPOSE) logs -f ms-simulateur-credit

## Rebuild l'image et redémarre uniquement le microservice
## (utile après un changement de code sans toucher à l'infra)
docker-rebuild:
	@echo "$(CYAN)▶ Rebuild + redémarrage du microservice...$(RESET)"
	@$(DOCKER_COMPOSE) up -d --build --no-deps ms-simulateur-credit
	@echo "$(GREEN)✔ Microservice redémarré$(RESET)"

# ==============================================================
# RACCOURCIS
# ==============================================================

## Lance l'infra seule + le microservice en local (sans Docker pour le MS)
dev: infra-up run