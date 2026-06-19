package bank.cbao.ms_simulateur_credit.dto.external;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * DTO mappant la réponse de l'API externe ms-parametrage.
 * Les champs inconnus sont ignorés ({@code ignoreUnknown = true}).
 */
@Getter
@Setter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class TypeCreditExterneDTO {

    private String id;
    private String code;
    private String codePays;
    private String libellePays;
    private String libelle;
    private boolean actif;

    private BigDecimal montantMin;
    private BigDecimal montantMax;
    private int dureeMinMois;
    private int dureeMaxMois;

    private BigDecimal tauxNominalMin;
    private BigDecimal tauxNominalMax;
    private BigDecimal tauxNominalDefaut;

    /** Peut être null dans l'API externe — défaut appliqué côté simulateur. */
    private BigDecimal coefficientTaxe;
}
