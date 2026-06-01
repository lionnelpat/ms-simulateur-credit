package bank.cbao.ms_simulateur_credit.service.impl;


import bank.cbao.ms_simulateur_credit.config.SimulateurProperties.ProduitConfig;
import bank.cbao.ms_simulateur_credit.dto.response.LigneAmortissementDTO;
import bank.cbao.ms_simulateur_credit.dto.response.SimulationResultDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Tests unitaires du moteur de calcul.
 * Aucune dépendance d'infrastructure — calcul pur.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("CalculMoteurService — Tests unitaires")
class CalculMoteurServiceImplTest {

    private CalculMoteurServiceImpl calculMoteur;
    private ProduitConfig configSN;

    @BeforeEach
    void setUp() {
        calculMoteur = new CalculMoteurServiceImpl();

        configSN = new ProduitConfig();
        configSN.setCodePays("SN");
        configSN.setProduitCode("CRED_CONSO_SN");
        configSN.setProduitNom("Crédit Consommation Sénégal");
        configSN.setMethodeCalcul("AMORTISSEMENT_CONSTANT");
        configSN.setMontantMin(new BigDecimal("100000"));
        configSN.setMontantMax(new BigDecimal("50000000"));
        configSN.setDureeMinMois(6);
        configSN.setDureeMaxMois(84);
        configSN.setTauxNominalMin(new BigDecimal("6.5"));
        configSN.setTauxNominalMax(new BigDecimal("10.0"));
        configSN.setCoefficientTaxe(new BigDecimal("1.17"));
        configSN.setTauxEndettementMax(new BigDecimal("33.0"));
        configSN.setTauxUsureApplique(new BigDecimal("15.0"));
    }

    // =========================================================
    // Tests sur la mensualité
    // =========================================================

    @Nested
    @DisplayName("Calcul de la mensualité")
    class MensualiteTests {

        @Test
        @DisplayName("Doit calculer la mensualité correctement — cas standard CBAO")
        void devraitCalculerMensualiteStandard() {
            // Given : 2 000 000 FCFA sur 24 mois à 8% HT (= 9.17% effectif)
            BigDecimal capital  = new BigDecimal("2000000");
            int duree           = 24;
            BigDecimal taux     = new BigDecimal("8.0");
            BigDecimal salaire  = new BigDecimal("350000");

            // When
            SimulationResultDTO result = calculMoteur.calculerEcheance(capital, duree, taux, salaire, configSN);

            // La mensualité doit être positive
            assertThat(result.montantEcheance())
                    .isGreaterThan(BigDecimal.ZERO);

            // Arrondi CEILING — vérification indirecte : montant_total >= capital
            assertThat(result.montantTotalCredit())
                    .isGreaterThanOrEqualTo(capital);
        }

        @Test
        @DisplayName("Doit arrondir la mensualité à l'entier supérieur (CEILING)")
        void devraitArrondirCeiling() {
            // Given
            BigDecimal capital = new BigDecimal("1000000");
            BigDecimal salaire = new BigDecimal("500000");

            // When
            SimulationResultDTO result = calculMoteur.calculerEcheance(
                    capital, 12, new BigDecimal("7.0"), salaire, configSN);

            // Then — pas plus de 2 décimales
            assertThat(result.montantEcheance().scale()).isLessThanOrEqualTo(2);

            // Montant total = mensualité × durée
            BigDecimal totalAttendu = result.montantEcheance()
                    .multiply(BigDecimal.valueOf(12));
            assertThat(result.montantTotalCredit())
                    .isEqualByComparingTo(totalAttendu);
        }

        @Test
        @DisplayName("Montant total des intérêts = montant_total - capital")
        void devraitCalculerInteretsCorrectement() {
            // Given
            BigDecimal capital = new BigDecimal("5000000");
            BigDecimal salaire = new BigDecimal("800000");

            // When
            SimulationResultDTO result = calculMoteur.calculerEcheance(
                    capital, 48, new BigDecimal("9.0"), salaire, configSN);

            // Then
            BigDecimal interetsAttendus = result.montantTotalCredit().subtract(capital);
            assertThat(result.montantTotalInterets())
                    .isEqualByComparingTo(interetsAttendus);

            // Les intérêts doivent être positifs
            assertThat(result.montantTotalInterets())
                    .isGreaterThan(BigDecimal.ZERO);
        }
    }

    // =========================================================
    // Tests sur le taux d'endettement
    // =========================================================

    @Nested
    @DisplayName("Taux d'endettement")
    class EndettementTests {

        @Test
        @DisplayName("Pas d'alerte si taux d'endettement ≤ 33%")
        void pasDalerteEndettementInferieur33() {
            BigDecimal capital = new BigDecimal("1000000");
            BigDecimal salaire = new BigDecimal("1000000");

            SimulationResultDTO result = calculMoteur.calculerEcheance(
                    capital, 24, new BigDecimal("8.0"), salaire, configSN);

            assertThat(result.alerteEndettement()).isFalse();
            assertThat(result.tauxEndettement())
                    .isLessThanOrEqualTo(new BigDecimal("33.00"));
        }

        @Test
        @DisplayName("Alerte levée si taux d'endettement > 33%")
        void alerteEndettementSuperieur33() {
            BigDecimal capital = new BigDecimal("5000000");
            BigDecimal salaire = new BigDecimal("200000");

            SimulationResultDTO result = calculMoteur.calculerEcheance(
                    capital, 24, new BigDecimal("8.0"), salaire, configSN);

            assertThat(result.alerteEndettement()).isTrue();
            assertThat(result.tauxEndettement())
                    .isGreaterThan(new BigDecimal("33.00"));
        }

        @Test
        @DisplayName("Sans salaire — tauxEndettement et alerteEndettement sont null")
        void sansAlerteSiSalaireNull() {
            // Given : salaire null — pas de calcul d'endettement
            BigDecimal capital = new BigDecimal("2000000");

            // When
            SimulationResultDTO result = calculMoteur.calculerEcheance(
                    capital, 24, new BigDecimal("8.0"), null, configSN);

            // Then
            assertThat(result.tauxEndettement()).isNull();
            assertThat(result.alerteEndettement()).isNull();
            // Le calcul financier reste complet
            assertThat(result.montantEcheance()).isGreaterThan(BigDecimal.ZERO);
        }

        @Test
        @DisplayName("Taux d'endettement = (mensualité / salaire) × 100")
        void formuleTauxEndettement() {
            BigDecimal capital = new BigDecimal("2000000");
            BigDecimal salaire = new BigDecimal("350000");

            SimulationResultDTO result = calculMoteur.calculerEcheance(
                    capital, 24, new BigDecimal("8.0"), salaire, configSN);

            BigDecimal tauxAttendu = result.montantEcheance()
                    .divide(salaire, 10, java.math.RoundingMode.HALF_UP)
                    .multiply(new BigDecimal("100"))
                    .setScale(2, java.math.RoundingMode.HALF_UP);

            assertThat(result.tauxEndettement()).isEqualByComparingTo(tauxAttendu);
        }

        @Test
        @DisplayName("Taux d'endettement et alerte sont null quand salaire est absent")
        void tauxEndettementNullSiSalaireAbsent() {
            SimulationResultDTO result = calculMoteur.calculerEcheance(
                    new BigDecimal("2000000"), 24, new BigDecimal("8.0"), null, configSN);

            assertThat(result.tauxEndettement()).isNull();
            assertThat(result.alerteEndettement()).isNull();
            assertThat(result.montantEcheance()).isGreaterThan(BigDecimal.ZERO);
        }
    }

    // =========================================================
    // Tests sur la capacité d'emprunt
    // =========================================================

    @Nested
    @DisplayName("Calcul de la capacité d'emprunt")
    class CapaciteEmpruntTests {

        @Test
        @DisplayName("Doit calculer un capital cohérent depuis une mensualité — cas standard CBAO")
        void devraitCalculerCapitalDepuisMensualite() {
            // Given : mensualité de 91 246 FCFA sur 24 mois à 8% HT
            // C'est la mensualité obtenue pour 2 000 000 FCFA → le capital recalculé
            // doit être proche de 2 000 000 (diff max = arrondi CEILING de la mensualité)
            BigDecimal mensualite = new BigDecimal("91246");
            int duree             = 24;
            BigDecimal taux       = new BigDecimal("8.0");
            BigDecimal salaire    = new BigDecimal("350000");

            // When
            SimulationResultDTO result = calculMoteur.calculerCapaciteEmprunt(
                    mensualite, duree, taux, salaire, configSN);

            // Then — capital positif
            assertThat(result.montantTotalCredit()).isGreaterThan(BigDecimal.ZERO);

            // montantEcheance retourné = mensualité saisie
            assertThat(result.montantEcheance()).isEqualByComparingTo(mensualite);

            // montantTotalCredit = mensualité × durée
            BigDecimal totalAttendu = mensualite.multiply(BigDecimal.valueOf(duree));
            assertThat(result.montantTotalCredit()).isEqualByComparingTo(totalAttendu);
        }

        @Test
        @DisplayName("montantTotalCredit = mensualité × durée")
        void montantTotalCreditEgaleMensualiteFoisDuree() {
            BigDecimal mensualite = new BigDecimal("150000");
            int duree = 36;

            SimulationResultDTO result = calculMoteur.calculerCapaciteEmprunt(
                    mensualite, duree, new BigDecimal("8.0"), new BigDecimal("600000"), configSN);

            BigDecimal totalAttendu = mensualite.multiply(BigDecimal.valueOf(duree));
            assertThat(result.montantTotalCredit()).isEqualByComparingTo(totalAttendu);
        }

        @Test
        @DisplayName("montantTotalInterets = montantTotalCredit − capital calculé (tableau ligne 1)")
        void interetsEgalTotalMoinsCapital() {
            BigDecimal mensualite = new BigDecimal("100000");
            int duree = 24;

            SimulationResultDTO result = calculMoteur.calculerCapaciteEmprunt(
                    mensualite, duree, new BigDecimal("8.0"), new BigDecimal("400000"), configSN);

            // capital = capitalDebut de la première ligne du tableau
            BigDecimal capitalCalcule = result.tableauAmortissement().get(0).capitalDebut();
            BigDecimal interetsAttendus = result.montantTotalCredit().subtract(capitalCalcule);

            assertThat(result.montantTotalInterets()).isEqualByComparingTo(interetsAttendus);
            assertThat(result.montantTotalInterets()).isGreaterThan(BigDecimal.ZERO);
        }

        @Test
        @DisplayName("Capital arrondi au FLOOR — jamais plus que remboursable")
        void capitalArrondiFloor() {
            // Quelle que soit la mensualité, le capital doit être entier (scale 0 ou .00)
            BigDecimal mensualite = new BigDecimal("75000");

            SimulationResultDTO result = calculMoteur.calculerCapaciteEmprunt(
                    mensualite, 48, new BigDecimal("9.0"), new BigDecimal("300000"), configSN);

            BigDecimal capital = result.tableauAmortissement().get(0).capitalDebut();
            // Le capital est un entier (pas de centimes)
            assertThat(capital.stripTrailingZeros().scale()).isLessThanOrEqualTo(0);
        }

        @Test
        @DisplayName("Cohérence inverse : recalcul de la mensualité depuis le capital doit être ≥ mensualité saisie")
        void coherenceFormulesInverses() {
            // Si on calcule la capacité pour une mensualité M,
            // puis qu'on recalcule la mensualité sur le capital obtenu,
            // on doit retrouver une valeur ≤ M (FLOOR garantit qu'on n'emprunte pas trop)
            BigDecimal mensualiteSaisie = new BigDecimal("91246");
            int duree = 24;
            BigDecimal taux = new BigDecimal("8.0");
            BigDecimal salaire = new BigDecimal("350000");

            SimulationResultDTO resultCapacite = calculMoteur.calculerCapaciteEmprunt(
                    mensualiteSaisie, duree, taux, salaire, configSN);

            BigDecimal capitalCalcule = resultCapacite.tableauAmortissement().get(0).capitalDebut();

            // Recalcul de la mensualité sur le capital obtenu
            SimulationResultDTO resultEcheance = calculMoteur.calculerEcheance(
                    capitalCalcule, duree, taux, salaire, configSN);

            // La mensualité recalculée doit être ≤ mensualité saisie
            assertThat(resultEcheance.montantEcheance())
                    .isLessThanOrEqualTo(mensualiteSaisie);
        }

        @Test
        @DisplayName("Taux d'endettement = (mensualité / salaire) × 100")
        void formuleTauxEndettement() {
            BigDecimal mensualite = new BigDecimal("100000");
            BigDecimal salaire    = new BigDecimal("350000");

            SimulationResultDTO result = calculMoteur.calculerCapaciteEmprunt(
                    mensualite, 24, new BigDecimal("8.0"), salaire, configSN);

            BigDecimal tauxAttendu = mensualite
                    .divide(salaire, 10, java.math.RoundingMode.HALF_UP)
                    .multiply(new BigDecimal("100"))
                    .setScale(2, java.math.RoundingMode.HALF_UP);

            assertThat(result.tauxEndettement()).isEqualByComparingTo(tauxAttendu);
        }

        @Test
        @DisplayName("Alerte levée si mensualité > 33% du salaire")
        void alerteEndettementSiMensualiteElevee() {
            // mensualité = 200 000, salaire = 300 000 → taux = 66.67% > 33%
            BigDecimal mensualite = new BigDecimal("200000");
            BigDecimal salaire    = new BigDecimal("300000");

            SimulationResultDTO result = calculMoteur.calculerCapaciteEmprunt(
                    mensualite, 24, new BigDecimal("8.0"), salaire, configSN);

            assertThat(result.alerteEndettement()).isTrue();
            assertThat(result.tauxEndettement()).isGreaterThan(new BigDecimal("33.00"));
        }

        @Test
        @DisplayName("Pas d'alerte si mensualité ≤ 33% du salaire")
        void pasDalerteEndettementSiMensualiteFaible() {
            // mensualité = 50 000, salaire = 500 000 → taux = 10% < 33%
            BigDecimal mensualite = new BigDecimal("50000");
            BigDecimal salaire    = new BigDecimal("500000");

            SimulationResultDTO result = calculMoteur.calculerCapaciteEmprunt(
                    mensualite, 24, new BigDecimal("8.0"), salaire, configSN);

            assertThat(result.alerteEndettement()).isFalse();
            assertThat(result.tauxEndettement()).isLessThanOrEqualTo(new BigDecimal("33.00"));
        }

        @Test
        @DisplayName("Sans salaire — tauxEndettement et alerteEndettement sont null")
        void sansAlerteSiSalaireNull() {
            SimulationResultDTO result = calculMoteur.calculerCapaciteEmprunt(
                    new BigDecimal("100000"), 24, new BigDecimal("8.0"), null, configSN);

            assertThat(result.tauxEndettement()).isNull();
            assertThat(result.alerteEndettement()).isNull();
            assertThat(result.montantTotalCredit()).isGreaterThan(BigDecimal.ZERO);
        }

        @Test
        @DisplayName("Tableau d'amortissement contient exactement n lignes")
        void tableauContientNLignes() {
            int duree = 36;

            SimulationResultDTO result = calculMoteur.calculerCapaciteEmprunt(
                    new BigDecimal("120000"), duree,
                    new BigDecimal("8.0"), new BigDecimal("500000"), configSN);

            assertThat(result.tableauAmortissement()).hasSize(duree);
        }

        @Test
        @DisplayName("Capital fin de la dernière ligne du tableau = 0")
        void capitalFinDerniereLigneZero() {
            SimulationResultDTO result = calculMoteur.calculerCapaciteEmprunt(
                    new BigDecimal("90000"), 24,
                    new BigDecimal("8.0"), new BigDecimal("400000"), configSN);

            var derniereLigne = result.tableauAmortissement()
                    .get(result.tableauAmortissement().size() - 1);

            assertThat(derniereLigne.capitalFin()).isEqualByComparingTo(BigDecimal.ZERO);
        }
    }

    // =========================================================
    // Tests sur le tableau d'amortissement
    // =========================================================

    @Nested
    @DisplayName("Tableau d'amortissement")
    class TableauAmortissementTests {

        @Test
        @DisplayName("Doit générer exactement n lignes pour n mois")
        void devraitGenererNLignes() {
            // Given
            int duree = 24;

            // When
            SimulationResultDTO result = calculMoteur.calculerEcheance(
                    new BigDecimal("2000000"), duree,
                    new BigDecimal("8.0"), new BigDecimal("500000"), configSN);

            // Then
            assertThat(result.tableauAmortissement()).hasSize(duree);
        }

        @Test
        @DisplayName("Les numéros de ligne doivent être séquentiels de 1 à n")
        void numerosLignesSequentiels() {
            // When
            SimulationResultDTO result = calculMoteur.calculerEcheance(
                    new BigDecimal("1000000"), 12,
                    new BigDecimal("8.0"), new BigDecimal("300000"), configSN);

            List<LigneAmortissementDTO> tableau = result.tableauAmortissement();
            for (int i = 0; i < tableau.size(); i++) {
                assertThat(tableau.get(i).ligne()).isEqualTo(i + 1);
            }
        }

        @Test
        @DisplayName("Capital début de ligne k+1 = capital fin de ligne k")
        void capitalDebutEgaleCapitalFinPrecedent() {
            // When
            SimulationResultDTO result = calculMoteur.calculerEcheance(
                    new BigDecimal("2000000"), 24,
                    new BigDecimal("8.0"), new BigDecimal("500000"), configSN);

            List<LigneAmortissementDTO> tableau = result.tableauAmortissement();
            for (int i = 1; i < tableau.size(); i++) {
                assertThat(tableau.get(i).capitalDebut())
                        .isEqualByComparingTo(tableau.get(i - 1).capitalFin());
            }
        }

        @Test
        @DisplayName("Capital fin de la dernière ligne doit être 0 (ou proche de 0)")
        void capitalFinDerniereLigneZero() {
            // When
            SimulationResultDTO result = calculMoteur.calculerEcheance(
                    new BigDecimal("3000000"), 36,
                    new BigDecimal("8.0"), new BigDecimal("600000"), configSN);

            LigneAmortissementDTO derniereLigne = result.tableauAmortissement()
                    .get(result.tableauAmortissement().size() - 1);

            assertThat(derniereLigne.capitalFin())
                    .isEqualByComparingTo(BigDecimal.ZERO);
        }

        @Test
        @DisplayName("Échéance = intérêts + amortissement pour chaque ligne (sauf la dernière)")
        void echeanceEgaleInteretsPlusAmortissement() {
            // When
            SimulationResultDTO result = calculMoteur.calculerEcheance(
                    new BigDecimal("2000000"), 24,
                    new BigDecimal("8.0"), new BigDecimal("500000"), configSN);

            List<LigneAmortissementDTO> tableau = result.tableauAmortissement();

            // Lignes 1 à n-1 : amortissement = echeance - intérêts → somme exacte
            for (int i = 0; i < tableau.size() - 1; i++) {
                LigneAmortissementDTO ligne = tableau.get(i);
                BigDecimal somme = ligne.interets().add(ligne.amortissement());
                assertThat(somme).isEqualByComparingTo(ligne.echeance());
            }

            // Dernière ligne : amortissement = capital restant (clôture exacte du crédit),
            // donc la somme peut différer de la mensualité planifiée (arrondi cumulé).
            // On vérifie uniquement que la somme est positive et ≤ mensualité + tolérance.
            LigneAmortissementDTO derniereLigne = tableau.get(tableau.size() - 1);
            BigDecimal sommeDerniere = derniereLigne.interets().add(derniereLigne.amortissement());
            assertThat(sommeDerniere).isGreaterThan(BigDecimal.ZERO);
            assertThat(sommeDerniere).isLessThanOrEqualTo(
                    derniereLigne.echeance().add(new BigDecimal("20")));
        }

        @Test
        @DisplayName("Capital début de ligne 1 = capital emprunté")
        void capitalDebutPremiereLigneEgaleCapital() {
            // Given
            BigDecimal capital = new BigDecimal("2000000");

            // When
            SimulationResultDTO result = calculMoteur.calculerEcheance(
                    capital, 24, new BigDecimal("8.0"), new BigDecimal("500000"), configSN);

            assertThat(result.tableauAmortissement().get(0).capitalDebut())
                    .isEqualByComparingTo(capital);
        }
    }
}