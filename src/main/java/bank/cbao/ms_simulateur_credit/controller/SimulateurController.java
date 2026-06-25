package bank.cbao.ms_simulateur_credit.controller;

import bank.cbao.ms_simulateur_credit.dto.request.PartagerSimulationRequestDTO;
import bank.cbao.ms_simulateur_credit.dto.request.SimulationRequestDTO;
import bank.cbao.ms_simulateur_credit.dto.request.SoumissionRequestDTO;
import bank.cbao.ms_simulateur_credit.dto.response.*;
import bank.cbao.ms_simulateur_credit.service.CatalogueService;
import bank.cbao.ms_simulateur_credit.service.SimulateurService;
import bank.cbao.ms_simulateur_credit.service.ZoneService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Controller REST du simulateur de crédit.
 * <p>
 * Endpoints publics (non authentifiés) — accessibles par tout prospect.
 * La sécurité est configurée dans SecurityConfig pour permettre l'accès
 * sans token Keycloak sur ces routes.
 * </p>
 * <p>
 * Responsabilité unique : recevoir, valider structurellement (@Valid)
 * et déléguer à SimulateurService. Aucune logique métier ici.
 * </p>
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/simulations")
@RequiredArgsConstructor
public class SimulateurController {

    private final SimulateurService simulateurService;
    private final CatalogueService catalogueService;
    private final ZoneService zoneService;

    /**
     * Retourne la liste des produits de crédit disponibles (depuis le cache Redis).
     * Utilisé par le frontend pour alimenter les selects pays/produit du simulateur.
     */
    @GetMapping("/produits")
    public ResponseEntity<List<ProduitCatalogueDTO>> getProduits() {
        log.debug("GET /produits");
        return ResponseEntity.ok(catalogueService.getProduits());
    }

    /**
     * Retourne la liste des zones et agences  disponibles (depuis le cache Redis).
     * Utilisé par le frontend pour alimenter les selects zones/agances du simulateur.
     */
    @GetMapping("/zones")
    public ResponseEntity<List<ZoneDTO>> getZoneWithAgences() {
        log.debug("GET /zones");
        return ResponseEntity.ok(zoneService.getZoneWithAgences());
    }

    /**
     * Force le rechargement du catalogue depuis ms-bo-credit et écrase Redis.
     * Utile après un ajout/modification de produit sans redémarrage.
     */
    @PostMapping("/produits/refresh")
    public ResponseEntity<Void> rafraichirCatalogue() {
        log.info("POST /produits/refresh — rechargement catalogue demandé");
        catalogueService.chargerProduits();
        return ResponseEntity.noContent().build();
    }

    /**
     * Force le rechargement des zones/agences depuis ms-bo-credit et écrase Redis.
     * Utile après un ajout/modification de zone ou agence sans redémarrage.
     */
    @PostMapping("/zones/refresh")
    public ResponseEntity<Void> rafraichirZones() {
        log.info("POST /zones/refresh — rechargement zones/agences demandé");
        zoneService.chargerZones();
        return ResponseEntity.noContent().build();
    }

    /**
     * Calcule une simulation du montant des échéances d'un credit sans persistance.
     * <p>
     * Le résultat est retourné immédiatement avec le tableau d'amortissement complet.
     * Aucune donnée n'est sauvegardée en base à cette étape.
     * </p>
     *
     * @param request paramètres de simulation (montant, durée, taux, salaire)
     * @return résultat calculé avec tableau d'amortissement
     */
    @PostMapping("/calculer-echeance")
    public ResponseEntity<SimulationResultDTO> calculerEcheance(
            @Valid @RequestBody SimulationRequestDTO request) {

        log.debug("POST /calculer-echeance — pays={}, produit={}",
                request.codePays(), request.produitCode());

        SimulationResultDTO result = simulateurService.calculerEcheance(request);
        return ResponseEntity.ok(result);
    }


    /**
     * Calcule une simulation de la capacité d'emprunt sans persistance.
     * <p>
     * Le résultat est retourné immédiatement avec le tableau d'amortissement complet.
     * Aucune donnée n'est sauvegardée en base à cette étape.
     * </p>
     *
     * @param request paramètres de simulation (montant, durée, taux, salaire)
     * @return résultat calculé avec tableau d'amortissement
     */
    @PostMapping("/calculer-capacite-emprunt")
    public ResponseEntity<SimulationResultDTO> calculerCapaciteEmprunt(
            @Valid @RequestBody SimulationRequestDTO request) {

        log.debug("POST /calculer-capacite-emprunt — pays={}, produit={}",
                request.codePays(), request.produitCode());

        SimulationResultDTO result = simulateurService.calculerCapaciteEmprunt(request);
        return ResponseEntity.ok(result);
    }

    /**
     * Soumet une simulation avec les coordonnées du prospect.
     * <p>
     * Le calcul est rejoué côté serveur à partir des inputs.
     * La simulation et le prospect sont persistés en une seule transaction.
     * </p>
     *
     * @param request simulation + données prospect (nom, prénom, téléphone, email, zone)
     * @return identifiant de simulation et message de confirmation
     */
    @PostMapping("/soumettre")
    public ResponseEntity<SoumissionResponseDTO> soumettre(
            @Valid @RequestBody SoumissionRequestDTO request) {

        log.debug("POST /soumettre — pays={}, produit={}, email={}",
                request.simulation().codePays(),
                request.simulation().produitCode(),
                request.prospect().email());

        SoumissionResponseDTO response = simulateurService.soumettre(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Envoie le récapitulatif de simulation par email au prospect.
     *
     * @param request email destinataire + paramètres de simulation
     * @return confirmation d'envoi
     */
    @PostMapping("/partager")
    public ResponseEntity<PartagerSimulationResponseDTO> partager(
            @Valid @RequestBody PartagerSimulationRequestDTO request) {

        log.debug("POST /partager — destinataire={} ({} {})", request.email(), request.prenom(), request.nom());

        PartagerSimulationResponseDTO response = simulateurService.partager(request);
        return ResponseEntity.ok(response);
    }

    /**
     * Génère et retourne le récapitulatif PDF de la simulation.
     * <p>
     * Le calcul est effectué côté serveur à partir des inputs.
     * Le document est retourné en téléchargement direct (Content-Disposition: attachment).
     * </p>
     *
     * @param request paramètres de simulation (identiques à /calculer)
     * @return fichier PDF en binaire
     */
    @PostMapping(value = "/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> genererPdf(
            @Valid @RequestBody SimulationRequestDTO request) {

        log.debug("POST /pdf — pays={}, produit={}", request.codePays(), request.produitCode());

        byte[] pdf = simulateurService.genererPdfSimulation(request);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"simulation-credit.pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
