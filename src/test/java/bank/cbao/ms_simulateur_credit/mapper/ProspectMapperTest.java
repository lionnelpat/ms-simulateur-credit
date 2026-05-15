package bank.cbao.ms_simulateur_credit.mapper;

import bank.cbao.ms_simulateur_credit.domain.entity.SimProspect;
import bank.cbao.ms_simulateur_credit.domain.entity.SimSimulation;
import bank.cbao.ms_simulateur_credit.dto.request.ProspectRequestDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ProspectMapper — Tests unitaires")
class ProspectMapperTest {

    private ProspectMapper mapper;
    private SimSimulation simulation;

    @BeforeEach
    void setUp() {
        mapper = new ProspectMapper();
        simulation = new SimSimulation();
        simulation.setId(42L);
    }

    @Test
    @DisplayName("Doit mapper tous les champs correctement")
    void devraitMapperTousLesChamps() {
        // Given
        ProspectRequestDTO dto = buildProspect("Diallo", "Mamadou",
                "+221771234567", "m.diallo@email.com", "SN_DAKAR_PLATEAU");

        // When
        SimProspect entity = mapper.toEntity(dto, simulation);

        // Then
        assertThat(entity.getNom()).isEqualTo("Diallo");
        assertThat(entity.getPrenom()).isEqualTo("Mamadou");
        assertThat(entity.getTelephone()).isEqualTo("+221771234567");
        assertThat(entity.getEmail()).isEqualTo("m.diallo@email.com");
        assertThat(entity.getZoneCode()).isEqualTo("SN_DAKAR_PLATEAU");
    }

    @Test
    @DisplayName("Doit convertir l'email en minuscules")
    void devraitMettreEmailEnMinuscules() {
        // Given : email en majuscules
        ProspectRequestDTO dto = buildProspect("Diallo", "Mamadou",
                "+221771234567", "M.DIALLO@EMAIL.COM", "SN_DAKAR_PLATEAU");

        // When
        SimProspect entity = mapper.toEntity(dto, simulation);

        // Then
        assertThat(entity.getEmail()).isEqualTo("m.diallo@email.com");
    }

    @Test
    @DisplayName("Doit supprimer les espaces en début et fin de nom")
    void devraitSupprimerEspacesNom() {
        // Given : nom avec espaces
        ProspectRequestDTO dto = buildProspect("  Diallo  ", "  Mamadou  ",
                "  +221771234567  ", "  m.diallo@email.com  ", "  SN_DAKAR_PLATEAU  ");

        // When
        SimProspect entity = mapper.toEntity(dto, simulation);

        // Then
        assertThat(entity.getNom()).isEqualTo("Diallo");
        assertThat(entity.getPrenom()).isEqualTo("Mamadou");
        assertThat(entity.getTelephone()).isEqualTo("+221771234567");
        assertThat(entity.getZoneCode()).isEqualTo("SN_DAKAR_PLATEAU");
    }

    @Test
    @DisplayName("zoneLibelle doit être null (comportement Itération 1)")
    void devraitMettreZoneLibelleNull() {
        // Given
        ProspectRequestDTO dto = buildProspect("Sow", "Fatou",
                "+22197654321", "f.sow@email.com", "BJ_COTONOU");

        // When
        SimProspect entity = mapper.toEntity(dto, simulation);

        // Then
        assertThat(entity.getZoneLibelle()).isNull();
    }

    @Test
    @DisplayName("Doit lier le prospect à la simulation fournie")
    void devraitLierLaSimulation() {
        // Given
        ProspectRequestDTO dto = buildProspect("Koné", "Ibrahim",
                "+22670123456", "i.kone@email.com", "BF_OUAGA");

        // When
        SimProspect entity = mapper.toEntity(dto, simulation);

        // Then
        assertThat(entity.getSimulation()).isSameAs(simulation);
    }

    // =========================================================
    // Builder utilitaire
    // =========================================================

    private ProspectRequestDTO buildProspect(String nom, String prenom,
                                              String telephone, String email, String zoneCode) {
        return ProspectRequestDTO.builder()
                .nom(nom)
                .prenom(prenom)
                .telephone(telephone)
                .email(email)
                .zoneCode(zoneCode)
                .build();
    }
}
