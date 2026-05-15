package bank.cbao.ms_simulateur_credit.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Builder;

/**
 * Coordonnées du prospect saisies dans le formulaire de contact
 * après affichage du résultat de simulation.
 */
@Builder
public record ProspectRequestDTO(

        @NotBlank(message = "Le nom est obligatoire")
        @Size(max = 100, message = "Le nom ne doit pas dépasser 100 caractères")
        String nom,

        @NotBlank(message = "Le prénom est obligatoire")
        @Size(max = 100, message = "Le prénom ne doit pas dépasser 100 caractères")
        String prenom,

        @NotBlank(message = "Le téléphone est obligatoire")
        @Pattern(
                regexp = "^\\+?[0-9]{8,15}$",
                message = "Le numéro de téléphone est invalide (format international attendu, ex: +221771234567)"
        )
        String telephone,

        @NotBlank(message = "L'email est obligatoire")
        @Email(message = "L'adresse email est invalide")
        @Size(max = 150, message = "L'email ne doit pas dépasser 150 caractères")
        String email,

        @NotBlank(message = "La zone est obligatoire")
        @Size(max = 50, message = "Le code zone ne doit pas dépasser 50 caractères")
        String zoneCode

) {}
