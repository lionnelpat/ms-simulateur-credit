package bank.cbao.ms_simulateur_credit.dto.external;

import bank.cbao.ms_simulateur_credit.dto.response.ZoneDTO;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

/**
 * Enveloppe de la réponse de l'API /api/v1/zones (ms-bo-credit).
 *
 * <pre>
 * {
 *   "success": true,
 *   "data": [
 *     { "zone": "PLATEAU", "nbAgences": 2, "agences": [...] }
 *   ]
 * }
 * </pre>
 *
 * <p>Pas de pagination — la liste complète est retournée en une seule fois.</p>
 */
@Getter
@Setter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ZonesResponseDTO {

    private boolean success;
    private List<ZoneDTO> data;
}
