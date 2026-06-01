package bank.cbao.ms_simulateur_credit.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Builder;

/**
 * Payload pour le partage d'une simulation par email.
 * Le prospect fournit ses coordonnées et accepte les CGU avant envoi.
 */
@Builder
public record PartagerSimulationRequestDTO(

        @NotBlank(message = "Le prénom est obligatoire")
        @Size(max = 100, message = "Le prénom ne peut pas dépasser 100 caractères")
        String prenom,

        @NotBlank(message = "Le nom est obligatoire")
        @Size(max = 100, message = "Le nom ne peut pas dépasser 100 caractères")
        String nom,

        @NotBlank(message = "L'adresse email est obligatoire")
        @Email(message = "L'adresse email n'est pas valide")
        String email,

        /**
         * Acceptation des Conditions Générales d'Utilisation.
         * Doit être explicitement à true — un false est rejeté avec 400.
         */
        @NotNull(message = "L'acceptation des CGU est obligatoire")
        @AssertTrue(message = "Vous devez accepter les Conditions Générales d'Utilisation pour recevoir la simulation")
        @JsonProperty("cgu_accepted")
        Boolean cguAccepted,

        @NotNull(message = "Les paramètres de simulation sont obligatoires")
        @Valid
        SimulationRequestDTO simulation

) {}
