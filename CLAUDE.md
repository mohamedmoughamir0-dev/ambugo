# CLAUDE.md — AmbuGo

Plateforme de transport sanitaire privé (PFA EMSI, binôme Mohamed Moughamir / Adam Boussid) :
mise en relation entre clients, ambulanciers indépendants et cliniques privées.

## Architecture

Microservices Spring Boot 3.3.5 + Spring Cloud 2023.0.3 (Java 17), frontend React + Vite,
authentification Keycloak 26 (OAuth2 / OpenID Connect), PostgreSQL 16, Kafka 3.9 (KRaft).
Ne pas changer ces choix (Keycloak, Spring Cloud, Kafka) sans accord du binôme.

| Composant | Port | Rôle |
|---|---|---|
| Keycloak (Docker) | 8080 | Realm `ambugo`, importé depuis `docker/keycloak/ambugo-realm.json` |
| PostgreSQL (Docker) | **5433** côté Windows (5432 dans Docker) | Une base par service + base `keycloak` (`docker/init-db.sql`) |
| Kafka (Docker) | 9092 | Événements entre services |
| config-service | 9999 | Spring Cloud Config, mode `native`, lit `config-repo/` |
| discovery-service | 8761 | Eureka |
| gateway-service | 8888 | Point d'entrée unique : `/api/**` → `lb://<service>` |
| user-service | 8081 | Inscription, profil (`/me`), validation des comptes par l'admin |
| frontend | 5173 | React, `react-oidc-context`, proxy `/api` → gateway |

PostgreSQL est exposé sur 5433 car un PostgreSQL installé sous Windows occupe souvent le port 5432.

### Keycloak
- Rôles du realm : `CLIENT`, `AMBULANCIER`, `GESTIONNAIRE_CLINIQUE`, `ADMIN` (enum `Role` identique).
- `ambugo-frontend` : client public, Authorization Code + PKCE (S256), direct access grant désactivé.
- `ambugo-user-service` : client confidentiel avec compte de service (`realm-admin`), utilisé par
  `KeycloakAdminClient` pour créer / activer / supprimer les comptes via l'API admin REST.
- Comptes : admin AmbuGo `admin@ambugo.ma` / `Admin123!` ; console Keycloak `admin` / `admin`.
- Les services sont des resource servers : ils vérifient les JWT (`issuer-uri` dans
  `config-repo/application.properties`) et lisent les rôles dans `realm_access.roles`.

### Inscription (user-service)
1. Création du compte dans Keycloak (client : activé ; ambulancier / clinique : désactivé).
2. Attribution du rôle, puis enregistrement du profil en base.
3. Si l'étape 2 échoue, le compte Keycloak est supprimé (compensation).
L'admin valide via `PUT /api/users/admin/{id}/valider`, ce qui active le compte dans Keycloak.

## Démarrage

1. `docker compose up -d`, puis attendre que
   http://localhost:8080/realms/ambugo/.well-known/openid-configuration réponde (~1 min).
2. Lancer **dans cet ordre** (depuis la racine du dépôt ou IntelliJ) :
   `config-service` → `discovery-service` → `gateway-service` → `user-service`.
3. Attendre ~30 s après le démarrage d'un service avant de l'appeler via la gateway
   (délai d'enregistrement Eureka, sinon 503).
4. Frontend : `cd frontend`, `npm install`, `npm run dev` → http://localhost:5173

Build : `mvn -q -f backend/pom.xml package -DskipTests` (Maven n'est pas forcément dans le PATH :
celui d'IntelliJ est dans `plugins/maven/lib/maven3/bin`). Tests : `mvn -f backend/user-service/pom.xml test`.

## Conventions

- **Français** partout : noms de classes / méthodes / variables métier, commentaires, messages d'erreur,
  messages de commit.
- Package racine : `ma.emsi.ambugo.<service>` (sous-packages `dto`, `model`, `repository`, `service`, `web`...).
- **Une base PostgreSQL par service** (`ambugo_user`, `ambugo_demande`, ...), ajoutée dans `docker/init-db.sql`.
  Aucun service ne lit la base d'un autre : on passe par l'API ou par Kafka.
- **Flyway** crée les tables (`src/main/resources/db/migration/V<n>__description.sql`) ;
  Hibernate est en `ddl-auto=validate`. Ne jamais modifier une migration déjà appliquée : en ajouter une nouvelle.
- **Swagger** (springdoc) sur chaque service : `http://localhost:<port>/swagger-ui.html`.
- **Erreurs** au format JSON `{"message": "..."}` (voir `GlobalExceptionHandler` de user-service) ;
  lever des `ResponseStatusException` avec un message en français.
- **Configuration** dans `config-repo/<service>.properties` (le `application.properties` du service
  contient seulement son nom et `spring.config.import`). Commun à tous : `config-repo/application.properties`.
- **Chaque nouveau service ajoute sa route** dans `config-repo/gateway-service.properties`
  (`Path=/api/<ressource>/**` → `lb://<nom-du-service>`).
- Tests unitaires : JUnit 5 + Mockito (`@ExtendWith(MockitoExtension.class)`), AssertJ.
- Secrets : seules les valeurs de développement déjà présentes sont commitées ;
  les vraies valeurs passent par variables d'environnement (ex. `KEYCLOAK_CLIENT_SECRET`).

## Workflow Git

- `main` : version stable (démo) ; `develop` : intégration ;
  `feature/<nom>` : une branche par fonctionnalité, créée depuis `develop`.
- Chaque fonctionnalité est fusionnée dans `develop` par **Pull Request** (relue par l'autre membre du binôme).
  `develop` est fusionnée dans `main` pour les versions de démo.
- Messages de commit clairs, en français.
