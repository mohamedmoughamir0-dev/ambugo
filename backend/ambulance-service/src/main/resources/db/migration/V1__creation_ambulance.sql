-- Une ambulance par ambulancier indépendant.
-- ambulancier_id = identifiant Keycloak de l'ambulancier (claim "sub" du token).
CREATE TABLE ambulance (
    id               BIGSERIAL PRIMARY KEY,
    ambulancier_id   VARCHAR(64)      NOT NULL UNIQUE,
    immatriculation  VARCHAR(20)      NOT NULL UNIQUE,
    type             VARCHAR(20)      NOT NULL,
    disponible       BOOLEAN          NOT NULL DEFAULT FALSE,
    lat              DOUBLE PRECISION,
    lng              DOUBLE PRECISION,
    date_position    TIMESTAMP,
    date_creation    TIMESTAMP        NOT NULL
);

-- Recherche des ambulances disponibles pour une nouvelle demande
CREATE INDEX idx_ambulance_disponible ON ambulance (disponible, date_position);

-- Demandes proposées à un ambulancier (les 5 plus proches reçoivent chaque demande.creee).
-- Copie des informations utiles de la demande : on ne lit jamais la base de demande-service.
CREATE TABLE demande_proposee (
    id                   BIGSERIAL PRIMARY KEY,
    demande_id           BIGINT           NOT NULL,
    ambulancier_id       VARCHAR(64)      NOT NULL,
    distance_km          DOUBLE PRECISION NOT NULL,
    adresse_depart       VARCHAR(255)     NOT NULL,
    adresse_destination  VARCHAR(255)     NOT NULL,
    lat_depart           DOUBLE PRECISION NOT NULL,
    lng_depart           DOUBLE PRECISION NOT NULL,
    type_transport       VARCHAR(20)      NOT NULL,
    date_souhaitee       TIMESTAMP        NOT NULL,
    date_creation        TIMESTAMP        NOT NULL,
    CONSTRAINT uk_demande_ambulancier UNIQUE (demande_id, ambulancier_id)
);

-- "Demandes proches" d'un ambulancier
CREATE INDEX idx_proposee_ambulancier ON demande_proposee (ambulancier_id, date_souhaitee);
