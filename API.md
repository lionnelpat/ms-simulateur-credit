# API — Simulateur de Crédit CBAO
**Version** : 1.0 · **Dernière mise à jour** : juin 2026

> Documentation destinée à l'équipe frontend.
> Toutes les routes listées ici sont publiques (pas d'authentification requise).

---

## Sommaire

1. [Vue d'ensemble](#1-vue-densemble)
2. [Conventions générales](#2-conventions-générales)
3. [Format des erreurs](#3-format-des-erreurs)
4. [Endpoints](#4-endpoints)
   - [POST /calculer-echeance](#41-post-calculer-echeance)
   - [POST /calculer-capacite-emprunt](#42-post-calculer-capacite-emprunt)
   - [POST /soumettre](#43-post-soumettre)
   - [POST /partager](#44-post-partager)
   - [POST /pdf](#45-post-pdf)
5. [Types TypeScript](#5-types-typescript)
6. [Codes produits & pays de référence](#6-codes-produits--pays-de-référence)

---

## 1. Vue d'ensemble

| Environnement | Base URL                        |
|---------------|---------------------------------|
| Local (dev)   | `http://localhost:8081`         |
| Docker (dev)  | `http://localhost:8081`         |
| Staging       | *(à configurer)*                |
| Production    | *(à configurer)*                |

**Préfixe commun de toutes les routes :** `/api/v1/simulations`

---

## 2. Conventions générales

- **Content-Type** : `application/json` pour toutes les requêtes et réponses (sauf `/pdf`)
- **Encodage** : UTF-8
- **Montants** : exprimés en **FCFA**, type `number` (pas de séparateur de milliers, pas de symbole monétaire)
- **Taux** : exprimés en **pourcentage décimal** — ex : `8.5` signifie 8,5 %
- **Durée** : toujours en **mois** (entier)
- **Nommage JSON** : `camelCase` côté Java ; la plupart des champs réponse sont en `camelCase`, sauf `alerte_endettement` et `email_destinataire` (snake_case via `@JsonProperty`)

---

## 3. Format des erreurs

### 3.1 Erreur de validation structurelle — `400 Bad Request`

Champ manquant, format incorrect, contrainte Bean Validation non respectée.

```json
{
  "timestamp": "2026-06-10T14:00:00.000+00:00",
  "status": 400,
  "errors": [
    {
      "field": "montant",
      "message": "Le montant doit être supérieur à 0"
    }
  ]
}
```

### 3.2 Erreur de validation métier — `422 Unprocessable Entity`

Paramètre structurellement valide mais hors des bornes du produit.

```json
{
  "code": "VALIDATION_ERROR",
  "errors": [
    {
      "champ": "montant",
      "message": "Le montant maximum est de 5 000 000 FCFA"
    },
    {
      "champ": "duree_mois",
      "message": "La durée maximale est de 84 mois"
    }
  ]
}
```

> ⚠ Stratégie **fail-all** : toutes les erreurs du même appel sont retournées en une seule réponse.

### 3.3 Anti-spam — `429 Too Many Requests`

Trop d'envois d'email vers la même adresse dans la fenêtre de temps configurée.

```json
{
  "message": "Limite d'envoi atteinte pour cette adresse email."
}
```

### 3.4 Erreur serveur — `500 Internal Server Error`

```json
{
  "message": "Une erreur interne est survenue. Veuillez réessayer ultérieurement."
}
```

---

## 4. Endpoints

---

### 4.1 `POST /calculer-echeance`

Calcule la **mensualité** et le tableau d'amortissement à partir d'un montant emprunté.
Aucune donnée n'est persistée.

**URL complète :** `POST /api/v1/simulations/calculer-echeance`

#### Corps de la requête

```json
{
  "codePays":    "SN",
  "produitCode": "CRED_CONSO_SN",
  "montant":     2000000,
  "dureeMois":   24,
  "taux":        8.5,
  "salaire":     350000
}
```

| Champ         | Type     | Obligatoire | Règles                                              |
|---------------|----------|-------------|-----------------------------------------------------|
| `codePays`    | `string` | ✅ Oui      | Exactement 2 caractères (ex : `"SN"`, `"CI"`)       |
| `produitCode` | `string` | ✅ Oui      | Code produit existant (voir §6)                     |
| `montant`     | `number` | ✅ Oui      | > 0, dans les bornes du produit (validation métier) |
| `dureeMois`   | `number` | ✅ Oui      | Entier ≥ 1, dans les bornes du produit              |
| `taux`        | `number` | ✅ Oui      | > 0, dans les bornes du produit                     |
| `salaire`     | `number` | ❌ Non      | > 0 si fourni — active le calcul du taux d'endettement |

#### Réponse `200 OK`

```json
{
  "montantEcheance":      91246,
  "montantTotalCredit":   2189904,
  "montantTotalInterets": 189904,
  "tauxEndettement":      26.07,
  "alerte_endettement":   false,
  "tableauAmortissement": [
    {
      "ligne":         1,
      "capitalDebut":  2000000,
      "interets":      14167,
      "amortissement": 77079,
      "capitalFin":    1922921,
      "echeance":      91246
    }
    // ... n lignes (une par mois)
  ]
}
```

| Champ                  | Type              | Présence                              | Description                                     |
|------------------------|-------------------|---------------------------------------|-------------------------------------------------|
| `montantEcheance`      | `number`          | Toujours                              | Mensualité en FCFA (arrondie au FCFA supérieur) |
| `montantTotalCredit`   | `number`          | Toujours                              | Total remboursé = mensualité × durée            |
| `montantTotalInterets` | `number`          | Toujours                              | Coût des intérêts = total − capital             |
| `tauxEndettement`      | `number \| null`  | Si `salaire` fourni                   | Taux d'endettement en % (ex : `26.07`)          |
| `alerte_endettement`   | `boolean \| null` | Si `salaire` fourni                   | `true` si taux d'endettement > 33 % (seuil BCEAO) |
| `tableauAmortissement` | `array`           | Toujours                              | Une ligne par mois (voir structure ci-dessus)   |

---

### 4.2 `POST /calculer-capacite-emprunt`

Calcule le **montant maximum empruntable** à partir d'une mensualité souhaitée (formule inverse).
Aucune donnée n'est persistée.

**URL complète :** `POST /api/v1/simulations/calculer-capacite-emprunt`

#### Corps de la requête

```json
{
  "codePays":    "SN",
  "produitCode": "CRED_CONSO_SN",
  "mensualite":  90000,
  "dureeMois":   24,
  "taux":        8.5,
  "salaire":     350000
}
```

| Champ         | Type     | Obligatoire | Règles                                              |
|---------------|----------|-------------|-----------------------------------------------------|
| `codePays`    | `string` | ✅ Oui      | 2 caractères                                        |
| `produitCode` | `string` | ✅ Oui      | Code produit existant                               |
| `mensualite`  | `number` | ✅ Oui      | > 0 — mensualité souhaitée en FCFA                  |
| `dureeMois`   | `number` | ✅ Oui      | Entier ≥ 1, dans les bornes du produit              |
| `taux`        | `number` | ✅ Oui      | > 0, dans les bornes du produit                     |
| `salaire`     | `number` | ❌ Non      | > 0 si fourni — active le taux d'endettement        |

> **Note :** `montant` n'est pas utilisé dans cet endpoint. Ne pas l'envoyer ou l'ignorer.

#### Réponse `200 OK`

Même structure que `/calculer-echeance`. Le champ `montantEcheance` retourné correspond au montant calculable (capacité d'emprunt), et `montantTotalCredit` / `tableauAmortissement` sont recalculés sur cette base.

---

### 4.3 `POST /soumettre`

Soumet une simulation avec les coordonnées du prospect.
**Persistance en base** (simulation + prospect liés en une transaction).

**URL complète :** `POST /api/v1/simulations/soumettre`

#### Corps de la requête

```json
{
  "simulation": {
    "codePays":    "SN",
    "produitCode": "CRED_CONSO_SN",
    "montant":     2000000,
    "dureeMois":   24,
    "taux":        8.5,
    "salaire":     350000
  },
  "prospect": {
    "nom":       "DIALLO",
    "prenom":    "Mamadou",
    "telephone": "+221771234567",
    "email":     "mamadou.diallo@email.com",
    "zoneCode":  "DK"
  }
}
```

**Champs `simulation`** : identiques à `/calculer-echeance` (voir §4.1).

**Champs `prospect`** :

| Champ       | Type     | Obligatoire | Règles                                            |
|-------------|----------|-------------|---------------------------------------------------|
| `nom`       | `string` | ✅ Oui      | Max 100 caractères                                |
| `prenom`    | `string` | ✅ Oui      | Max 100 caractères                                |
| `telephone` | `string` | ✅ Oui      | Format international `+?[0-9]{8,15}` (ex : `+221771234567`) |
| `email`     | `string` | ✅ Oui      | Adresse email valide, max 150 caractères          |
| `zoneCode`  | `string` | ✅ Oui      | Code agence/zone, max 50 caractères               |

#### Réponse `201 Created`

```json
{
  "simulationId": 42,
  "message": "Votre demande a bien été enregistrée. Un conseiller vous contactera prochainement."
}
```

| Champ          | Type     | Description                                |
|----------------|----------|--------------------------------------------|
| `simulationId` | `number` | Identifiant de la simulation persistée     |
| `message`      | `string` | Message de confirmation affiché au prospect|

---

### 4.4 `POST /partager`

Envoie le récapitulatif de simulation par **email** au prospect (via le microservice ms-notification).

**URL complète :** `POST /api/v1/simulations/partager`

#### Corps de la requête

```json
{
  "prenom":       "Mamadou",
  "nom":          "DIALLO",
  "email":        "mamadou.diallo@email.com",
  "cgu_accepted": true,
  "simulation": {
    "codePays":    "SN",
    "produitCode": "CRED_CONSO_SN",
    "montant":     2000000,
    "dureeMois":   24,
    "taux":        8.5,
    "salaire":     350000
  }
}
```

| Champ          | Type      | Obligatoire | Règles                                        |
|----------------|-----------|-------------|-----------------------------------------------|
| `prenom`       | `string`  | ✅ Oui      | Max 100 caractères                            |
| `nom`          | `string`  | ✅ Oui      | Max 100 caractères                            |
| `email`        | `string`  | ✅ Oui      | Adresse email valide                          |
| `cgu_accepted` | `boolean` | ✅ Oui      | **Doit être `true`** — `false` renvoie un 400 |
| `simulation`   | `object`  | ✅ Oui      | Mêmes champs que `/calculer-echeance`         |

> ⚠ **Nommage JSON :** le champ s'appelle `cgu_accepted` (snake_case), pas `cguAccepted`.

#### Réponse `200 OK`

```json
{
  "message":           "Bonjour Mamadou, votre simulation vous sera envoyée sous quelques instants à l'adresse mamadou.diallo@email.com.",
  "email_destinataire": "mamadou.diallo@email.com"
}
```

> L'email est envoyé de manière **asynchrone**. La réponse 200 confirme que l'envoi a été déclenché, pas que l'email est arrivé dans la boîte.

> ⚠ **Anti-spam actif** : un même email ne peut pas recevoir plusieurs fois la même simulation dans une courte fenêtre de temps. Réponse `429` dans ce cas.

---

### 4.5 `POST /pdf`

Génère et retourne le récapitulatif de simulation en **PDF** (téléchargement direct).

**URL complète :** `POST /api/v1/simulations/pdf`

**Content-Type réponse :** `application/pdf`

#### Corps de la requête

```json
{
  "codePays":    "SN",
  "produitCode": "CRED_CONSO_SN",
  "montant":     2000000,
  "dureeMois":   24,
  "taux":        8.5,
  "salaire":     350000
}
```

Mêmes champs que `/calculer-echeance` (voir §4.1).

#### Réponse `200 OK`

- **Content-Type :** `application/pdf`
- **Content-Disposition :** `attachment; filename="simulation-credit.pdf"`
- **Body :** flux binaire PDF

#### Exemple d'intégration frontend (téléchargement)

```typescript
async function telechargerPdf(params: SimulationRequest): Promise<void> {
  const response = await fetch('/api/v1/simulations/pdf', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(params),
  });

  if (!response.ok) throw new Error('Erreur génération PDF');

  const blob = await response.blob();
  const url  = URL.createObjectURL(blob);
  const a    = document.createElement('a');
  a.href     = url;
  a.download = 'simulation-credit.pdf';
  a.click();
  URL.revokeObjectURL(url);
}
```

---

## 5. Types TypeScript

Copiez-collez ces interfaces dans votre projet frontend.

```typescript
// ─── Requêtes ────────────────────────────────────────────────────────────────

export interface SimulationRequest {
  codePays:    string;       // 2 caractères, ex : "SN"
  produitCode: string;       // ex : "CRED_CONSO_SN"
  montant?:    number;       // FCFA — obligatoire pour /calculer-echeance et /soumettre
  mensualite?: number;       // FCFA — obligatoire pour /calculer-capacite-emprunt
  dureeMois:   number;       // entier ≥ 1
  taux:        number;       // % décimal, ex : 8.5
  salaire?:    number;       // FCFA — optionnel, active le taux d'endettement
}

export interface ProspectRequest {
  nom:       string;   // max 100 car.
  prenom:    string;   // max 100 car.
  telephone: string;   // format international, ex : "+221771234567"
  email:     string;
  zoneCode:  string;   // code agence/zone, ex : "DK"
}

export interface SoumissionRequest {
  simulation: SimulationRequest;
  prospect:   ProspectRequest;
}

export interface PartagerRequest {
  prenom:       string;
  nom:          string;
  email:        string;
  cgu_accepted: true;           // toujours true — boolean littéral
  simulation:   SimulationRequest;
}

// ─── Réponses ────────────────────────────────────────────────────────────────

export interface LigneAmortissement {
  ligne:         number;
  capitalDebut:  number;
  interets:      number;
  amortissement: number;
  capitalFin:    number;
  echeance:      number;
}

export interface SimulationResult {
  montantEcheance:      number;
  montantTotalCredit:   number;
  montantTotalInterets: number;
  tauxEndettement:      number | null;  // null si salaire absent
  alerte_endettement:   boolean | null; // null si salaire absent
  tableauAmortissement: LigneAmortissement[];
}

export interface SoumissionResponse {
  simulationId: number;
  message:      string;
}

export interface PartagerResponse {
  message:           string;
  email_destinataire: string;
}

// ─── Erreurs ─────────────────────────────────────────────────────────────────

export interface ErreurChamp {
  champ:   string;
  message: string;
}

export interface ValidationErrorResponse {
  code:   'VALIDATION_ERROR';
  errors: ErreurChamp[];
}
```

---

## 6. Codes produits & pays de référence

> Ces valeurs sont issues du paramétrage Consul / `application.yaml`.
> Contactez l'équipe backend si vous avez besoin d'ajouter un produit ou un pays.

### Codes pays supportés

| Code | Pays      |
|------|-----------|
| `SN` | Sénégal   |
| `CI` | Côte d'Ivoire *(si configuré)* |

### Codes produits (exemples)

| Code              | Libellé                         |
|-------------------|---------------------------------|
| `CRED_CONSO_SN`   | Crédit Consommation Sénégal     |
| `CRED_IMMO_SN`    | Crédit Immobilier Sénégal       |
| `CRED_AUTO_SN`    | Crédit Auto Sénégal             |

---

## 7. Récapitulatif des routes

| Méthode | Route                               | Description                          | HTTP succès |
|---------|-------------------------------------|--------------------------------------|-------------|
| POST    | `/api/v1/simulations/calculer-echeance`       | Calcule la mensualité                | 200         |
| POST    | `/api/v1/simulations/calculer-capacite-emprunt` | Calcule le capital empruntable     | 200         |
| POST    | `/api/v1/simulations/soumettre`     | Soumet et persiste la simulation     | 201         |
| POST    | `/api/v1/simulations/partager`      | Envoie le récap par email            | 200         |
| POST    | `/api/v1/simulations/pdf`           | Télécharge le récap en PDF           | 200         |
