package bank.cbao.ms_simulateur_credit.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Builder;

import java.math.BigDecimal;

/**
 * Payload de la requête de calcul ou de soumission d'une simulation.
 * Les validations structurelles (format, non-null) sont faites ici via Bean Validation.
 * Les validations métier (bornes min/max selon le produit) sont faites dans SimulateurService.
 */
@Builder
public record SimulationRequestDTO(

        @NotBlank(message = "Le code pays est obligatoire")
        @Size(min = 2, max = 2, message = "Le code pays doit être composé de 2 caractères (ex: SN)")
        String codePays,

        @NotBlank(message = "Le code produit est obligatoire")
        String produitCode,

        @DecimalMin(value = "0", inclusive = false, message = "Le montant doit être supérieur à 0")
        BigDecimal montant,

        @DecimalMin(value = "0", inclusive = false, message = "La mensualité doit être supérieur à 0")
        BigDecimal mensualite,

        @NotNull(message = "La durée est obligatoire")
        @Min(value = 1, message = "La durée doit être supérieure à 0")
        Integer dureeMois,

        @NotNull(message = "Le taux est obligatoire")
        @DecimalMin(value = "0", inclusive = false, message = "Le taux doit être supérieur à 0")
        BigDecimal taux,

        @DecimalMin(value = "0", inclusive = false, message = "Le salaire doit être supérieur à 0")
        BigDecimal salaire

) {}
