package bank.cbao.ms_simulateur_credit.domain.enums;

import java.time.LocalDateTime;

public enum Periode {

    SEPT_JOURS(7),
    TRENTE_JOURS(30),
    SOIXANTE_JOURS(60),
    TOUT(90);

    private final int jours;

    Periode(int jours) {
        this.jours = jours;
    }

    public LocalDateTime dateDebut() {
        return LocalDateTime.now().minusDays(jours);
    }
}
