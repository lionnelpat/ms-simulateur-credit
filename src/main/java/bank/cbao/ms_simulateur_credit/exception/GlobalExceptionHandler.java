package bank.cbao.ms_simulateur_credit.exception;


import bank.cbao.ms_simulateur_credit.dto.response.ValidationErrorResponseDTO;
import bank.cbao.ms_simulateur_credit.dto.response.ValidationErrorResponseDTO.ErreurChamp;
import bank.cbao.ms_simulateur_credit.exception.LimiteEnvoisAtteintException;
import bank.cbao.ms_simulateur_credit.exception.SimulationDejaPartageException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Gestionnaire global des exceptions — intercepte toutes les exceptions
 * non traitées dans les controllers et retourne une réponse structurée.
 * <p>
 * Hiérarchie de traitement :
 * 1. Violations Bean Validation (@Valid) → 400 Bad Request
 * 2. Violations règles métier → 422 Unprocessable Entity
 * 3. Paramétrage indisponible → 503 Service Unavailable
 * 4. Toute autre exception → 500 Internal Server Error
 * </p>
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * Gère les violations Bean Validation (@NotNull, @Size, @Email...).
     * Retourne HTTP 400 avec le détail de chaque champ invalide.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ValidationErrorResponseDTO> handleBeanValidation(
            MethodArgumentNotValidException ex) {

        List<ErreurChamp> erreurs = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(this::toErreurChamp)
                .toList();

        log.warn("Validation structurelle échouée : {} erreur(s)", erreurs.size());
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ValidationErrorResponseDTO.of(erreurs));
    }

    /**
     * Gère les violations des règles métier (bornes produit, taux d'usure...).
     * Retourne HTTP 422 Unprocessable Entity.
     */
    @ExceptionHandler(ValidationMetierException.class)
    public ResponseEntity<ValidationErrorResponseDTO> handleValidationMetier(
            ValidationMetierException ex) {

        log.warn("Validation métier échouée : {}", ex.getMessage());
        return ResponseEntity
                .status(HttpStatus.UNPROCESSABLE_ENTITY)
                .body(ValidationErrorResponseDTO.of(ex.getErreurs()));
    }

    /**
     * Gère l'indisponibilité du paramétrage produit.
     * Retourne HTTP 503 Service Unavailable.
     */
    @ExceptionHandler(ParametrageIndisponibleException.class)
    public ResponseEntity<Map<String, String>> handleParametrageIndisponible(
            ParametrageIndisponibleException ex) {

        log.error("Paramétrage indisponible : {}", ex.getMessage());
        return ResponseEntity
                .status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(errorBody("PARAMETRAGE_INDISPONIBLE", ex.getMessage()));
    }

    /**
     * Gère les dépassements de la limite d'envoi d'email (anti-spam).
     * Retourne HTTP 429 Too Many Requests.
     */
    @ExceptionHandler(LimiteEnvoisAtteintException.class)
    public ResponseEntity<Map<String, String>> handleLimiteEnvois(LimiteEnvoisAtteintException ex) {
        log.warn("Limite anti-spam atteinte : {}", ex.getMessage());
        return ResponseEntity
                .status(HttpStatus.TOO_MANY_REQUESTS)
                .body(errorBody("LIMITE_ENVOIS_ATTEINTE", ex.getMessage()));
    }

    /**
     * Gère la tentative de repartage d'une simulation déjà envoyée (déduplication 24h).
     * Retourne HTTP 409 Conflict.
     */
    @ExceptionHandler(SimulationDejaPartageException.class)
    public ResponseEntity<Map<String, String>> handleSimulationDejaPartagee(
            SimulationDejaPartageException ex) {
        log.warn("Déduplication — simulation déjà partagée : {}", ex.getMessage());
        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(errorBody("SIMULATION_DEJA_PARTAGEE", ex.getMessage()));
    }

    /**
     * Gère les erreurs d'accès à la base de données.
     * Retourne HTTP 503 pour indiquer que le service est temporairement indisponible.
     */
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<Map<String, String>> handleDataAccess(DataAccessException ex) {
        log.error("Erreur d'accès BDD : {}", ex.getMessage(), ex);
        return ResponseEntity
                .status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(errorBody("ERREUR_BASE_DONNEES",
                        "Le service est temporairement indisponible. Veuillez réessayer ultérieurement."));
    }

    /**
     * Filet de sécurité — capture toute exception non traitée.
     * Retourne HTTP 500 sans exposer les détails techniques.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> handleException(Exception ex) {
        log.error("Erreur inattendue : {}", ex.getMessage(), ex);
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(errorBody("ERREUR_INTERNE",
                        "Une erreur inattendue s'est produite. Veuillez réessayer ultérieurement."));
    }

    // =========================================================
    // Méthodes utilitaires privées
    // =========================================================

    private ErreurChamp toErreurChamp(FieldError fieldError) {
        return new ErreurChamp(fieldError.getField(), fieldError.getDefaultMessage());
    }

    private Map<String, String> errorBody(String code, String message) {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("code", code);
        body.put("message", message);
        return body;
    }
}
