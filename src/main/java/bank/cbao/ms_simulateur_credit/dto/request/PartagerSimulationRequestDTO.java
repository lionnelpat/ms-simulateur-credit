package bank.cbao.ms_simulateur_credit.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

@Builder
public record PartagerSimulationRequestDTO(

    @NotBlank(message = "L'adresse email du destinataire est obligatoire")
    @Email(message = "L'adresse email n'est pas valide")
    String emailDestinataire,

    @NotNull(message = "Les paramètres de simulation sont obligatoires")
    @Valid
    SimulationRequestDTO simulation
) {}
