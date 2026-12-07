-- Demandes de transport publiées par les clients.
-- client_id = identifiant Keycloak du client (claim "sub" du token), jamais envoyé par le client lui-même.
CREATE TABLE demande_transport (
    id                  BIGSERIAL PRIMARY KEY,
    client_id           VARCHAR(64)      NOT NULL,
    adresse_depart      VARCHAR(255)     NOT NULL,
    lat_depart          DOUBLE PRECISION NOT NULL,
    lng_depart          DOUBLE PRECISION NOT NULL,
    adresse_destination VARCHAR(255)     NOT NULL,
    lat_destination     DOUBLE PRECISION NOT NULL,
    lng_destination     DOUBLE PRECISION NOT NULL,
    clinique_id         BIGINT,
    date_souhaitee      TIMESTAMP        NOT NULL,
    type_transport      VARCHAR(20)      NOT NULL,
    statut              VARCHAR(20)      NOT NULL,
    date_creation       TIMESTAMP        NOT NULL
);

-- "Mes demandes" : recherche par client, la plus récente en premier
CREATE INDEX idx_demande_client ON demande_transport (client_id, date_creation DESC);
CREATE INDEX idx_demande_statut ON demande_transport (statut);
