# Brief Mohamed : Sprint 2 + Sprint 3 (ambulance-service, reservation-service, écrans)

À lire avec `docs/CONTEXTE-PROJET.md` (décisions, contrats Kafka section 8, recette section 9).
Les maquettes HTML sont dans `docs/maquettes/` (ouvrir dans le navigateur, largeur 390 px).

---

## 1. Ce qu'on construit

Le parcours complet, de la demande à la note :

1. Le client crée une demande (fait, Adam) → `demande.creee`.
2. **ambulance-service** reçoit l'événement et trouve les 5 ambulanciers **disponibles** les plus proches
   (Haversine), avec le bon type d'ambulance.
3. Ces ambulanciers voient la demande et **proposent leur prix** (reservation-service, `Offre`).
4. Le client **compare les offres** et en **réserve** une → `reservation.confirmee`.
5. L'ambulancier fait avancer la **mission** (en route → pris en charge → arrivé → terminé) → `mission.terminee`.
6. Le client **note** l'ambulancier (1 à 5 étoiles + commentaire).

---

## 2. Ordre des tickets Jira et branches

Une branche **par epic**, un commit **par ticket** (clé Jira dans le message), une PR par branche.

| Ordre | Branche | Tickets |
|---|---|---|
| 1 | `feature/AMB-24-ambulance-service` | AMB-24 → AMB-25 → AMB-27 → AMB-28 |
| 2 | `feature/AMB-32-reservation-service` | AMB-32 → AMB-30 → AMB-29 → AMB-31 → AMB-36 → AMB-35 |
| 3 | `feature/design-maquettes` | passage de tout le frontend au design des maquettes (voir section 5) |

La branche 2 part de `develop` **après** la fusion de la branche 1.
La branche 3 peut se faire en parallèle, mais elle touche les pages d'Adam : **le prévenir avant**.

---

## 3. ambulance-service (port 8083, base `ambugo_ambulance`)

Suivre la recette de la section 9 du contexte, en copiant la structure de demande-service
(sécurité, `GlobalExceptionHandler`, `KafkaConfig`, variables `DB_HOST` / `DB_PASSWORD` / `KAFKA_SERVERS`).

**Tables (Flyway `V1__creation_ambulance.sql`)**
- `ambulance` : `id`, `ambulancier_id` (id Keycloak, **unique**), `immatriculation` (unique),
  `type` (`ASSIS` / `ALLONGE` / `MEDICALISE`), `disponible` (bool), `lat`, `lng`,
  `date_position`, `date_creation`.
- `demande_proposee` : `id`, `demande_id`, `ambulancier_id`, `distance_km`, `adresse_depart`,
  `adresse_destination`, `lat_depart`, `lng_depart`, `type_transport`, `date_souhaitee`,
  `date_creation`. Unicité (`demande_id`, `ambulancier_id`).

**Compatibilité des types** : une ambulance `MEDICALISE` peut faire ASSIS, ALLONGE et MEDICALISE ;
une `ALLONGE` peut faire ASSIS et ALLONGE ; une `ASSIS` seulement ASSIS.

**API (rôle `AMBULANCIER` sauf mention)**
- `POST /api/ambulances/moi` : enregistrer son ambulance (AMB-25).
- `GET /api/ambulances/moi` : son ambulance (404 si aucune → l'écran propose de l'enregistrer).
- `PUT /api/ambulances/moi/disponibilite` `{ "disponible": true }` (AMB-27).
- `PUT /api/ambulances/moi/position` `{ "lat": .., "lng": .. }` (AMB-27). Le frontend l'envoie
  toutes les 30 s quand l'ambulancier est disponible (`navigator.geolocation`).
- `GET /api/ambulances/demandes-proches` : les demandes proposées à cet ambulancier, encore ouvertes.

**Kafka (AMB-28)** : `@KafkaListener(topics = "demande.creee", groupId = "ambulance-service")`.
Calcul Haversine sur les ambulances disponibles et compatibles, avec une position de moins de 10 min,
garder les 5 plus proches, enregistrer une ligne `demande_proposee` pour chacune.
Ignorer un message déjà traité (même `demandeId`) : le listener doit être idempotent.

Route gateway : `/api/ambulances/**` → `lb://ambulance-service`.
Tests : Haversine, compatibilité des types, sélection des 5 plus proches, idempotence.

---

## 4. reservation-service (port 8084, base `ambugo_reservation`)

**Tables (Flyway)**
- `offre` : `id`, `demande_id`, `ambulancier_id`, `prix` (numeric 10,2 > 0), `message` (facultatif),
  `statut` (`PROPOSEE` / `ACCEPTEE` / `REFUSEE` / `EXPIREE`), `date_expiration` (création + 3 min),
  `date_creation`. Une seule offre par (`demande_id`, `ambulancier_id`).
- `reservation` : `id`, `demande_id` (**unique**), `offre_id`, `client_id`, `ambulancier_id`, `prix`,
  `statut` (`CONFIRMEE` / `EN_ROUTE` / `PRIS_EN_CHARGE` / `ARRIVE` / `TERMINEE` / `ANNULEE`),
  `version` (**`@Version`**, verrou optimiste), `date_creation`.
- `historique_statut` : `id`, `reservation_id`, `statut`, `date`.
- `avis` : `id`, `reservation_id` (unique), `client_id`, `ambulancier_id`, `note` (1 à 5),
  `commentaire`, `date`.

**API**
- `POST /api/offres` (AMBULANCIER) `{ demandeId, prix, message }` (AMB-30).
  Refuser si la demande n'a pas été proposée à cet ambulancier (appel OpenFeign à ambulance-service,
  ou vérification via `demande_proposee`), ou si elle est déjà réservée.
- `GET /api/offres/demande/{demandeId}` (CLIENT propriétaire) : offres non expirées, avec le nom
  de l'ambulancier, sa note moyenne, son nombre d'avis, le type d'ambulance et la distance (AMB-29).
- `POST /api/reservations` (CLIENT) `{ offreId }` (AMB-29 + AMB-31) : accepte l'offre, refuse les autres,
  crée la réservation, publie `reservation.confirmee` **après le commit**. Deux acceptations en même
  temps → la seconde reçoit **409** grâce à `@Version` + l'unicité sur `demande_id`.
- `GET /api/reservations/mes-reservations` (CLIENT) et `GET /api/reservations/missions` (AMBULANCIER).
- `GET /api/reservations/{id}` : client ou ambulancier de la réservation (suivi).
- `PUT /api/reservations/{id}/statut` (AMBULANCIER) `{ statut }` (AMB-36) : seulement l'étape suivante,
  ajoute une ligne d'historique ; à `TERMINEE`, publie `mission.terminee`.
- `POST /api/reservations/{id}/avis` (CLIENT) `{ note, commentaire }` (AMB-35), seulement si TERMINEE,
  une seule fois.
- `GET /api/avis/ambulancier/{id}/resume` : `{ moyenne, nombre }`.

Formats `reservation.confirmee` et `mission.terminee` : **exactement** ceux de la section 8 du contexte.
Routes gateway : `/api/offres/**`, `/api/reservations/**`, `/api/avis/**` → `lb://reservation-service`.
Tests : verrou optimiste (deux acceptations), transitions de statut, avis unique, offre expirée.

> Côté Adam : demande-service devra écouter `reservation.confirmee` (statut CONFIRMEE) et
> `mission.terminee` (statut TERMINEE). Le lui signaler dans la PR.

---

## 5. Design : suivre les maquettes (décision du 7 déc. 2026)

**Toute l'application passe au design des maquettes** (bleu, police Inter), y compris les pages
existantes (accueil, inscription, demande). Les écrans client et ambulancier sont pensés **mobile**
(390 px) : sur ordinateur, on centre une colonne de 480 px maximum. Les écrans admin restent larges.

**Adaptations obligatoires** (les maquettes datent d'avant les décisions) :
- Pas de société : « Société A » devient **le nom de l'ambulancier** (ex. « Youssef B. »),
  et « A-03 » devient **l'immatriculation**. Les écrans `Soc*` et `Tarifs` ne sont pas faits.
- Le prix n'est pas estimé : c'est **le prix proposé** par l'ambulancier (« 450 MAD », sans « ≈ »).
- Les cartes (images statiques dans les maquettes) sont faites avec **react-leaflet** (composant
  `CarteTrajet.jsx` d'Adam à réutiliser).
- Types de transport de l'appli : Assis / Allongé / Médicalisé (pas « Standard / Réanimation »).

**Couleurs** (à mettre en variables CSS dans `styles.css`) :

| Rôle | Valeur |
|---|---|
| Fond de page | `#F4F6F8` |
| Texte | `#14171C` · secondaire `#3A4250` · discret `#5B6472` |
| Bordure carte | `#E1E5EA` · bordure champ `#C9D1DA` · fond neutre `#EEF1F4` |
| Primaire | `#1F5FD6` · foncé (survol, actif) `#174AA8` · fond clair `#E8EFFC` |
| Succès / disponible | `#1E7F4F` · badge fond `#E6F0EA` texte `#22603F` |
| Attention (minuteur) | fond `#FBF1D6` texte `#7A5300` |
| Étoiles | `#B7791F` |
| Badge violet (type) | fond `#EFEDFF` texte `#4B3BA8` |
| Urgence 141/15 | fond `#FDE8E8` texte `#A11B1B` (version sombre : fond `#3A1616`, texte `#FCE3E3`) |
| En-tête sombre (ambulancier) | fond `#14171C`, sous-titre `#C3C9D2` |

**Composants** :
- Police **Inter** 400/500/600/700 (Google Fonts), titres 20–22 px gras, texte 13–15 px.
- Carte : fond blanc, bordure 1 px `#E1E5EA`, rayon 12 px, padding 14 px. Carte sélectionnée :
  bordure 2 px primaire.
- Bouton principal : primaire, texte blanc, rayon 10 px, padding 15 px, 16–17 px gras, pleine largeur,
  dans une barre blanche collée en bas (bordure haute). Bouton secondaire : blanc, bordure `#C9D1DA`.
- Pastilles de choix (tri, type) : rayon 999 px ; choisie = bordure 2 px primaire + fond `#E8EFFC`.
- Badges de statut : 12 px, 600, padding 3×8, rayon 6.
- Étapes de mission : une barre de 5 px par étape, active `#9DB8EC` / faite primaire / à venir `#E1E5EA`.
- Barre de navigation basse (client, ambulancier) : fond blanc, icônes 22 px + libellé 12 px,
  actif `#174AA8` gras.
- Interrupteur « Disponible » : 52×30 px, vert `#1E7F4F` quand actif.

**Écrans à faire, avec leur maquette :**

| Écran | Maquette | Ticket |
|---|---|---|
| Ambulancier, accueil : interrupteur disponible, carte avec sa position, stats du jour | `AmbAccueil.html` | AMB-27 (+ AMB-25 si pas d'ambulance) |
| Ambulancier, demandes proches + **proposer un prix** (même style que `AmbNouvelle` : carte, détails, champ prix + bouton « Envoyer mon offre » en bas) | `AmbNouvelle.html` | AMB-28, AMB-30 |
| Ambulancier, mission en cours : carte, étapes, bouton de l'étape suivante | `AmbMission.html` | AMB-36 |
| Ambulancier, historique : stats + liste | `AmbHistorique.html` | AMB-36 |
| Client, comparer les offres : tri Prix / Note / Délai, carte par offre, « Réserver » | `CliOffres.html` | AMB-29 |
| Client, suivi du transport : carte, étapes, infos ambulancier, « Appeler » | `CliSuivi.html` | AMB-31, AMB-36 |
| Client, mes transports + **noter** | `CliHistorique.html` | AMB-35 |
| Pages existantes restylées (accueil, inscription, demande) | `Connexion`, `Inscription`, `CliDemande` | design |

Ne pas mettre de texte qui « sonne IA » : phrases courtes, simples, comme dans les maquettes.

---

## 6. Règles communes

- Variables d'environnement comme les autres services (`DB_HOST`, `DB_PASSWORD`, `KEYCLOAK_URL`,
  `KAFKA_SERVERS`), aucun mot de passe dans Git.
- Erreurs en JSON `{ "message": "..." }`, en français.
- Mettre à jour `docs/CONTEXTE-PROJET.md` (section 6 « Où on s'est arrêté », section 5 services)
  à la fin de chaque branche.
- Tester chaque ticket avant de passer au suivant, et passer le ticket Jira à « Terminé ».
