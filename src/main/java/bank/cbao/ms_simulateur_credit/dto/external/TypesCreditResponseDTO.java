package bank.cbao.ms_simulateur_credit.dto.external;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

/**
 * Enveloppe de la réponse paginée de l'API /api/v1/types-credit.
 *
 * <pre>
 * {
 *   "success": true,
 *   "data": {
 *     "content": [...],
 *     "last": true,
 *     "totalPages": 1
 *   }
 * }
 * </pre>
 */
@Getter
@Setter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class TypesCreditResponseDTO {

    private boolean success;
    private Data data;

    @Getter
    @Setter
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Data {
        private List<TypeCreditExterneDTO> content;
        private boolean last;
        private int totalPages;
        private int totalElements;
    }
}
