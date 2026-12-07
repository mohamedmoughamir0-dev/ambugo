# AmbuGo

Plateforme de transport sanitaire privé : mise en relation entre patients, ambulanciers indépendants et cliniques privées.
PFA 5e année EMSI : Mohamed Moughamir et Adam Boussid, encadrés par M. Omar El Beggar.

## Architecture

| Service | Port | Rôle |
|---|---|---|
| Keycloak | 8080 | Authentification (OAuth2 / OpenID Connect), realm `ambugo` |
| config-service | 9999 | Configuration centralisée (dossier `config-repo/`) |
| discovery-service | 8761 | Annuaire Eureka |
| gateway-service | 8888 | Point d'entrée unique de l'API |
| user-service | 8081 | Profils, inscription, validation des comptes |
| frontend | 5173 | React (Vite) |
| PostgreSQL | 5433 | Une base par microservice (5433 côté Windows, 5432 dans Docker) |
| Kafka | 9092 | Événements entre services |

## Démarrage

1. Infrastructure : `docker compose up -d` (attendre ~30 s que Keycloak soit prêt)
2. Dans IntelliJ, lancer dans cet ordre :
   1. `ConfigServiceApplication`
   2. `DiscoveryServiceApplication`
   3. `GatewayServiceApplication`
   4. `UserServiceApplication`
3. Frontend : `cd frontend`, `npm install`, `npm run dev`, puis ouvrir http://localhost:5173

## Comptes de test

| Usage | Identifiant | Mot de passe |
|---|---|---|
| Administrateur AmbuGo | admin@ambugo.ma | Admin123! |
| Console Keycloak (http://localhost:8080) | admin | admin |

## Liens utiles

- Eureka : http://localhost:8761
- Swagger user-service : http://localhost:8081/swagger-ui.html
- Config d'un service : http://localhost:9999/user-service/default

## Git

- `main` : version stable (démo)
- `develop` : intégration
- `feature/...` : une branche par fonctionnalité, fusionnée dans `develop` par Pull Request
