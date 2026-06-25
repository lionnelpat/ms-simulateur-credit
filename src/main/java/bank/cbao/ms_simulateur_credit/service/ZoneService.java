package bank.cbao.ms_simulateur_credit.service;

import bank.cbao.ms_simulateur_credit.dto.response.ZoneDTO;

import java.util.List;

/**
 * Contrat du service de zones/agences.
 *
 * <p>Responsabilités :</p>
 * <ul>
 *   <li>Charger les zones/agences depuis l'API externe ms-bo-credit</li>
 *   <li>Les indexer dans Redis pour accès rapide</li>
 *   <li>Exposer la liste formatée au frontend, avec rechargement automatique
 *       depuis ms-bo-credit si le cache Redis est vide</li>
 * </ul>
 */
public interface ZoneService {

    /**
     * Charge (ou recharge) les zones/agences depuis l'API externe et les stocke dans Redis.
     * Appelé au démarrage par {@code ZoneInitializer}.
     * Peut être rappelé manuellement pour forcer un rafraîchissement.
     */
    void chargerZones();

    /**
     * Retourne la liste des zones et agences formatée pour le client frontend.
     * Source : Redis. Si le cache est vide, contacte ms-bo-credit pour le
     * recharger avant de retourner le résultat.
     */
    List<ZoneDTO> getZoneWithAgences();
}
