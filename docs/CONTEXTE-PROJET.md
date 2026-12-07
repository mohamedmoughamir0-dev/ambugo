# AmbuGo — Contexte du projet (à lire en premier)

> **Pour Claude :** ce document décrit le projet AmbuGo, les décisions déjà prises, ce qui est fait,
> qui fait quoi, et comment travailler. Les règles techniques détaillées (ports, conventions, démarrage)
> sont dans `CLAUDE.md` à la racine du dépôt. **Ne remets pas en cause les décisions de la section 3
> sans demander** : elles ont été validées par l'encadrant ou par le binôme.
> Réponds en **français**, simplement, et explique chaque modification.

Dernière mise à jour : 7 décembre 2026, par Mohamed.

---

## 1. Le projet en bref

- **Nom :** AmbuGo
- **Cadre :** projet de fin d'année (PFA), 5e année EMSI, filière Développement et Systèmes d'Information
- **Binôme :** Mohamed Moughamir et Adam Boussid
- **Encadrant :** M. Omar El Beggar
- **Dépôt :** https://github.com/mohamedmoughamir0-dev/ambugo (branches `main` / `develop` / `feature/*`)

**L'idée :** une plateforme de **transport sanitaire privé, non urgent**. Elle met en relation :
- des **clients** (patients ou proches) qui ont besoin d'un transport en ambulance (sortie d'hôpital,
  rendez-vous médical, transfert vers une clinique…) ;
- des **ambulanciers indépendants**, qui proposent leur prix ;
- des **cliniques privées**, qui reçoivent des patients.

C'est une **marketplace** : le client publie une demande, les ambulanciers proches font une offre avec
leur prix, le client choisit.

**Hors périmètre :** les urgences vitales. L'application affiche toujours
« Urgence vitale ? Appelez le 141 (SAMU) ou le 15 (Protection civile) ». Pas de police dans l'application.

---

## 2. Les acteurs (rôles Keycloak)

| Rôle | Qui | Ce qu'il fait | Compte |
|---|---|---|---|
| `CLIENT` | patient ou proche | demande un ambulancier, compare les offres, choisit, suit la mission, note l'ambulancier | actif dès l'inscription |
| `AMBULANCIER` | ambulancier indépendant | gère son ambulance, se déclare disponible, **propose un prix** pour les demandes proches, met à jour la mission | **en attente** jusqu'à validation par l'admin (matricule vérifié) |
| `GESTIONNAIRE_CLINIQUE` | clinique privée | répond aux demandes d'admission, gère lits et spécialités | **en attente** jusqu'à validation par l'admin |
| `ADMIN` | équipe AmbuGo | valide ou refuse les ambulanciers et cliniques, supervise l'activité | créé dans Keycloak (`admin@ambugo.ma`) |

---

## 3. Décisions déjà prises (ne pas changer sans accord)

1. **Secteur privé**, transport **non vital** (demande de l'encadrant).
2. **Pas de société d'ambulances** : seulement des **ambulanciers indépendants**.
3. **Le prix est fixé librement par l'ambulancier**, pour chaque demande. Il n'y a **pas** de tarif
   calculé selon la distance (pas de formule forfait + prix au km). *(Consigne de l'encadrant.)*
4. Architecture **microservices Spring Cloud**, comme dans les TP du cours : Config Server, Eureka,
   Gateway, OpenFeign.
5. **Kafka** pour les événements entre services (pas RabbitMQ).
6. **Keycloak** pour l'authentification (OAuth2 / OpenID Connect). On ne code pas de login maison.
7. **Une base PostgreSQL par service.** Un service ne lit jamais la base d'un autre.
8. **Flyway** pour les tables, **Swagger** sur chaque service, erreurs au format `{"message": "..."}`.
9. Tout en **français** : code métier, messages, commits.
10. La partie **DevOps / Chaos Engineering** (Kubernetes, CI/CD, Chaos Mesh) est un **bonus** à la fin.
    La priorité est l'application.

---

## 4. Le parcours principal (ce qu'on construit)

1. Le **client** crée une demande : départ, destination (adresse ou clinique), date, type de transport.
2. `demande-service` enregistre la demande et publie l'événement Kafka **`demande.creee`**.
3. `ambulance-service` reçoit l'événement et cherche les **ambulanciers disponibles les plus proches**
   (5 au maximum, distance calculée avec la formule de Haversine).
4. Ces ambulanciers voient la demande et **proposent chacun leur prix** (`reservation-service`).
   Une offre **expire au bout de 3 minutes** si le client ne l'a pas choisie.
5. Le **client** compare les offres (prix, note, distance) et **en choisit une**. `reservation-service`
   crée la réservation et publie **`reservation.confirmee`**. L'ambulance est réservée avec un verrou
   optimiste, pour qu'elle ne soit pas prise deux fois.
6. L'ambulancier met à jour la mission : en route, arrivé, patient pris en charge, terminée.
   À la fin, l'événement **`mission.terminee`** est publié.
7. Le client **note** l'ambulancier. La note moyenne est mise à jour.
8. Si la destination est une **clinique**, `clinique-service` envoie une **demande d'admission** à la
   clinique, qui l'accepte ou la refuse.

---

## 5. Architecture et services

| Service | Port | Base | Responsable | État |
|---|---|---|---|---|
| Keycloak (Docker) | 8080 | `keycloak` | — | ✅ fait |
| PostgreSQL (Docker) | **5433** (Windows) | — | — | ✅ fait |
| Kafka (Docker) | 9092 | — | — | ✅ fait (pas encore utilisé) |
| config-service | 9999 | — | Mohamed | ✅ fait |
| discovery-service (Eureka) | 8761 | — | Mohamed | ✅ fait |
| gateway-service | 8888 | — | Mohamed | ✅ fait (route `/api/users/**`) |
| user-service | 8081 | `ambugo_user` | Mohamed | ✅ fait |
| frontend React | 5173 | — | les deux | ✅ accueil, inscription, connexion, espace admin |
| **demande-service** | 8082 | `ambugo_demande` | **Adam** | ⏳ à faire |
| ambulance-service | 8083 | `ambugo_ambulance` | Mohamed | ⏳ à faire |
| reservation-service | 8084 | `ambugo_reservation` | Mohamed | ⏳ à faire |
| clinique-service | 8085 | `ambugo_clinique` | Adam | ⏳ à faire (après demande-service) |

Les bases `ambugo_demande`, `ambugo_ambulance`, `ambugo_reservation` et `ambugo_clinique` **existent déjà**
(créées par `docker/init-db.sql`).

**Identité de l'utilisateur :** dans chaque service, l'utilisateur connecté vient du **token JWT**
(`jwt.getSubject()` = identifiant Keycloak). On ne fait **jamais** confiance à un `clientId` envoyé
dans le corps de la requête. Les rôles sont dans `realm_access.roles` : reprendre le `SecurityConfig`
de user-service.

---

## 6. Où on s'est arrêté (7 décembre 2026)

**Fait et fusionné dans `develop` (branche `feature/auth`, Mohamed) :**
- Docker : PostgreSQL 16 (port 5433), Kafka 3.9, Keycloak 26 avec le realm `ambugo` importé
  automatiquement (4 rôles, client `ambugo-frontend`, client `ambugo-user-service`, compte admin).
- Spring Cloud : config-service, discovery-service, gateway-service.
- user-service :
  - inscription : le compte est créé dans Keycloak puis le profil en base, avec compensation si
    l'enregistrement échoue ;
  - `GET /api/users/me` ;
  - liste des comptes en attente, validation et refus par l'admin (activation dans Keycloak) ;
  - erreurs 401 / 403 en JSON, tests unitaires.
- Frontend React :
  - page d'accueil ;
  - inscription avec choix du rôle (matricule obligatoire pour un ambulancier) ;
  - connexion par la page Keycloak (`react-oidc-context`, PKCE) ;
  - espace connecté, avec la validation des comptes pour l'admin.

**Testé :** inscription client (actif), inscription ambulancier (en attente, connexion refusée par
Keycloak), validation par l'admin (connexion acceptée ensuite).

**Fait par Adam (PR #2 et #3) :** demande-service (création, liste, consultation, annulation,
événement Kafka `demande.creee`) et la page « Demander un ambulancier » avec carte OpenStreetMap.

**Serveur partagé Azure (Mohamed) :** PostgreSQL et Keycloak tournent sur une machine Azure, pour que
les deux binômes voient les mêmes comptes et les mêmes données (voir section 10, « Serveur partagé »).

**Pas encore fait :** offres, réservations, missions, cliniques.

---

## 7. Qui fait quoi

### Adam : `demande-service` puis `clinique-service`

**Tâche A1 : demande-service (branche `feature/demande-service`)**
1. Créer le service en suivant la recette de la section 9 : port **8082**, base `ambugo_demande`.
2. Table et entité `DemandeTransport` (migration Flyway `V1__creation_demande.sql`) :
   - `id`
   - `client_id` : identifiant Keycloak, pris dans le token
   - `adresse_depart`, `lat_depart`, `lng_depart`
   - `adresse_destination`, `lat_destination`, `lng_destination`
   - `clinique_id` : facultatif
   - `date_souhaitee`
   - `type_transport` : `ASSIS` / `ALLONGE` / `MEDICALISE`
   - `statut` : `EN_ATTENTE_OFFRES` / `CONFIRMEE` / `EN_COURS` / `TERMINEE` / `ANNULEE`
   - `date_creation`
3. API (toutes derrière la Gateway, avec le token) :
   - `POST /api/demandes` : rôle `CLIENT`, crée une demande ;
   - `GET /api/demandes/mes-demandes` : rôle `CLIENT`, ses demandes, la plus récente en premier ;
   - `GET /api/demandes/{id}` : le client propriétaire, ou un ambulancier ;
   - `PUT /api/demandes/{id}/annuler` : le client propriétaire, seulement si `EN_ATTENTE_OFFRES`.
4. Route dans `config-repo/gateway-service.properties` : `/api/demandes/**` → `lb://demande-service`.
5. **Kafka** : à chaque création, publier sur le topic `demande.creee` (voir section 8).
6. Tests unitaires du service (règles : rôle, annulation seulement en attente…).
7. Frontend : page **« Demander un ambulancier »** pour le client. Elle contient un formulaire et une
   carte **react-leaflet + OpenStreetMap** pour placer le départ et la destination, puis la liste de
   « Mes demandes ». Le bandeau 141 / 15 doit rester visible.
8. Pull Request vers `develop`, relue par Mohamed.

**Tâche A2 (après A1) : clinique-service.** Cliniques, lits et spécialités, demandes d'admission
(`EN_ATTENTE` / `ACCEPTEE` / `REFUSEE`). À détailler ensemble avant de commencer.

### Mohamed : `ambulance-service` puis `reservation-service`

**Tâche M1 : ambulance-service (port 8083).** L'ambulancier enregistre son ambulance (immatriculation,
type), se déclare disponible ou indisponible, et met à jour sa position. Le service consomme
`demande.creee`, puis sélectionne les 5 ambulanciers disponibles les plus proches (Haversine).

**Tâche M2 : reservation-service (port 8084).**
- L'ambulancier **propose un prix** (une `Offre` : `demandeId`, `ambulancierId`, `prix`, statut,
  expiration à 3 min).
- Le client voit les offres et en accepte une : on crée la `Reservation` et on publie
  `reservation.confirmee`.
- Suivi de la mission (`HistoriqueStatut`), puis `mission.terminee`, puis l'avis et la note.

### Ensemble
- Les écrans React de chaque rôle (tableaux de bord), le rapport LaTeX, la démo.
- Bonus à la fin : Docker pour chaque service, Kubernetes, CI/CD, Chaos Engineering.

---

## 8. Contrats entre services (à respecter des deux côtés)

Les noms de topics et les formats JSON doivent être **identiques** chez l'émetteur et le récepteur.
Si l'un de nous veut les changer, il prévient l'autre et met à jour ce fichier.

**`demande.creee`** : émis par demande-service, lu par ambulance-service.
```json
{
  "demandeId": 12,
  "clientId": "3f2a9c1e-…",
  "depart":      { "adresse": "Bd Zerktouni, Casablanca", "lat": 33.5899, "lng": -7.6239 },
  "destination": { "adresse": "Clinique Al Amal, Casablanca", "lat": 33.5731, "lng": -7.5898 },
  "cliniqueId": 3,
  "dateSouhaitee": "2026-12-10T09:30:00",
  "typeTransport": "ALLONGE"
}
```
`cliniqueId` vaut `null` si la destination n'est pas une clinique.

**`reservation.confirmee`** : émis par reservation-service, lu par demande-service (statut `CONFIRMEE`)
et par clinique-service (création de la demande d'admission).
```json
{ "reservationId": 5, "demandeId": 12, "offreId": 9, "ambulancierId": "a81b…", "prix": 450.00 }
```

**`mission.terminee`** : émis par reservation-service, lu par demande-service (statut `TERMINEE`).
```json
{ "reservationId": 5, "demandeId": 12, "ambulancierId": "a81b…", "dateFin": "2026-12-10T10:45:00" }
```

**Côté Spring :** Spring Kafka. `KafkaTemplate<String, Object>` avec un `JsonSerializer` pour envoyer,
et `@KafkaListener(topics = "demande.creee", groupId = "<nom-du-service>")` pour recevoir. L'adresse du
broker est déjà dans `config-repo/application.properties` (`spring.kafka.bootstrap-servers=localhost:9092`).

---

## 9. Recette pour ajouter un nouveau service

1. Créer `backend/<nom>-service` : Spring Boot 3.3.5, Java 17, package `ma.emsi.ambugo.<nom>`.
   Dépendances : web, data-jpa, validation, postgresql, flyway-core + flyway-database-postgresql,
   oauth2-resource-server, eureka-client, config-client, actuator, springdoc 2.6.0
   (et spring-kafka si besoin). Copier le `pom.xml` de user-service et adapter.
2. `src/main/resources/application.properties` : seulement `spring.application.name=<nom>-service`
   et `spring.config.import=optional:configserver:http://localhost:9999`.
3. `config-repo/<nom>-service.properties` : `server.port`, `spring.datasource.url`
   (`jdbc:postgresql://localhost:5433/ambugo_<nom>`), user et mot de passe `ambugo`,
   `spring.jpa.hibernate.ddl-auto=validate`.
4. Migration `src/main/resources/db/migration/V1__creation_<table>.sql`.
5. Entités, repository, service, contrôleur `/api/<ressource>`, `GlobalExceptionHandler`
   (copier celui de user-service).
6. Sécurité : copier le `SecurityConfig` (et `ErreursSecurite`) de user-service, puis adapter les règles.
7. Route dans `config-repo/gateway-service.properties` (`routes[N]`, avec l'index suivant).
8. Ajouter `<module>` dans `backend/pom.xml`.
9. Redémarrer config-service puis gateway-service pour qu'ils prennent la nouvelle configuration.

---

## 10. Lancer le projet

Le détail est dans `CLAUDE.md` et `README.md`. En résumé :
1. Prérequis : Git, Java 17, Node 20, Docker Desktop (lancé), IntelliJ.
2. `docker compose up -d`, puis attendre environ 1 minute que Keycloak soit prêt.
3. IntelliJ : clic droit sur `backend/pom.xml`, puis **Add as Maven Project**. Lancer dans l'ordre
   **config → discovery → gateway → user** (puis les nouveaux services).
4. `cd frontend`, `npm install`, `npm run dev`, puis ouvrir http://localhost:5173
5. Comptes : admin AmbuGo `admin@ambugo.ma` / `Admin123!` · console Keycloak http://localhost:8080
   `admin` / `admin`, realm **ambugo**.
6. Base de données dans IntelliJ : `localhost`, port **5433**, `ambugo` / `ambugo`.

**Pièges connus :**
- Un PostgreSQL installé sous Windows occupe le port 5432. C'est pour ça que Docker est sur **5433**.
- Dans la console Keycloak, penser à passer du realm `master` au realm **`ambugo`**.
- Après le démarrage d'un service, attendre environ 30 s avant de l'appeler par la Gateway (sinon
  erreur 503, le temps de l'enregistrement dans Eureka).
- La table `utilisateur` est créée par Flyway au premier démarrage de user-service.

### Serveur partagé (Azure)

- Machine `ambugo-serveur` (Ubuntu 24.04, France Central), IP publique **20.199.40.104**.
  Elle s'éteint automatiquement à 23h ; Mohamed la rallume depuis le portail Azure si besoin.
- Y tournent : PostgreSQL (port **5433**), Keycloak (port **8080**) et Kafka (port **9092**).
  Les microservices et le frontend restent sur chaque PC.
- Les ports ne sont ouverts que pour les IP de Mohamed et d'Adam (règle Azure
  `autoriser-ambugo-dev`). Nouvelle IP (autre Wi-Fi) : l'envoyer à Mohamed, il l'ajoute.
- Les mots de passe sont dans `~/ambugo/.env` sur le serveur. **Jamais dans Git ni dans le chat.**
  Mohamed les donne à Adam en privé.
- **Utiliser le serveur au lieu de Docker local :**
  - IntelliJ, dans la configuration de lancement de chaque service métier (user, demande, ...),
    champ *Environment variables* :
    `KEYCLOAK_URL=http://20.199.40.104:8080;DB_HOST=20.199.40.104;DB_PASSWORD=<mot de passe>;KAFKA_SERVERS=20.199.40.104:9092`
  - Frontend : créer `frontend/.env.local` avec `VITE_KEYCLOAK_URL=http://20.199.40.104:8080`,
    puis relancer `npm run dev`.
  - Sans ces variables, tout reste en local comme avant (Docker sur le PC).
- Console Keycloak du serveur : http://20.199.40.104:8080, utilisateur `admin` + mot de passe du `.env`.
- Lire les événements Kafka depuis le serveur (SSH) : utiliser le port interne **19092**, par ex.
  `docker exec ambugo-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:19092 --topic demande.creee --from-beginning`
  (le port 9092 annonce l'IP publique, réservée aux PC). Le `docker-compose.override.yml` du serveur
  n'est pas dans Git : il contient les mots de passe (via `.env`), le redémarrage auto et les ports Kafka.

---

## 11. Suivi des tâches : Jira

Toutes les tâches sont dans Jira : **https://mohamedmoughamir04.atlassian.net**, projet **AmbuGo
(clé AMB)**, tableau Scrum, sprints de 2 semaines.
- Epics : AMB-1 Socle (terminé), AMB-3 Authentification (terminé), AMB-4 Demandes (Adam),
  AMB-2 Ambulances (Mohamed), AMB-8 Offres et réservations (Mohamed), AMB-6 Cliniques (Adam),
  AMB-5 Interfaces, AMB-7 Rapport, AMB-9 Bonus DevOps.
- Les tickets d'Adam portent le label `adam`, ceux de Mohamed le label `mohamed`.
- **Convention :** la branche Git reprend la clé du ticket (`feature/AMB-21-demande-service`), et le
  message de commit aussi (`AMB-19 : création d'une demande`). Le ticket passe « En cours » quand on
  commence, « Revue en cours » quand la Pull Request est ouverte, « Terminé » après la fusion.

---

## 12. Façon de travailler (Git)

- On ne travaille **jamais** directement sur `main` ni sur `develop`.
- Avant chaque nouvelle tâche :
  ```
  git switch develop
  git pull
  git switch -c feature/<nom>
  ```
- Une tâche se termine par une Pull Request vers `develop`, relue par l'autre membre du binôme.
- Quand l'un de nous fusionne une Pull Request, les deux font `git switch develop` puis `git pull`.
- Chacun travaille surtout dans **son** service, pour éviter les conflits. Les fichiers partagés
  (`config-repo/gateway-service.properties`, `backend/pom.xml`, `frontend/src/App.jsx`) : petits
  changements, et on prévient l'autre.
- Messages de commit en français, clairs (« demande-service : création et liste des demandes »).

---

## 13. Prompt de départ pour Claude (Adam)

> Lis `docs/CONTEXTE-PROJET.md` et `CLAUDE.md`. Je suis Adam. Je commence l'epic Jira **AMB-4
> (demande-service)**, ticket par ticket : AMB-21, puis AMB-19, AMB-20, AMB-23 et AMB-26, sur la
> branche `feature/AMB-21-demande-service`. Suis la recette de la section 9,
> les conventions de `CLAUDE.md` et le contrat Kafka `demande.creee` de la section 8.
> Avance étape par étape, explique-moi en français ce que tu fais, et ne change pas l'architecture
> ni les contrats sans me demander. À la fin, donne-moi comment tester (Swagger et interface).
