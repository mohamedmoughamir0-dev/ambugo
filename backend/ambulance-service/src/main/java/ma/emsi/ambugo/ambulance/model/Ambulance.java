package ma.emsi.ambugo.ambulance.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "ambulance")
public class Ambulance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Identifiant Keycloak de l'ambulancier (claim "sub" du token). Une seule ambulance par ambulancier. */
    @Column(name = "ambulancier_id", nullable = false, unique = true, length = 64)
    private String ambulancierId;

    @Column(nullable = false, unique = true, length = 20)
    private String immatriculation;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TypeTransport type;

    @Column(nullable = false)
    private boolean disponible;

    /** Dernière position connue (null tant que l'ambulancier ne l'a pas envoyée). */
    private Double lat;
    private Double lng;

    @Column(name = "date_position")
    private LocalDateTime datePosition;

    @Column(name = "date_creation", nullable = false, updatable = false)
    private LocalDateTime dateCreation;

    @PrePersist
    void avantCreation() {
        dateCreation = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getAmbulancierId() { return ambulancierId; }
    public void setAmbulancierId(String ambulancierId) { this.ambulancierId = ambulancierId; }
    public String getImmatriculation() { return immatriculation; }
    public void setImmatriculation(String immatriculation) { this.immatriculation = immatriculation; }
    public TypeTransport getType() { return type; }
    public void setType(TypeTransport type) { this.type = type; }
    public boolean isDisponible() { return disponible; }
    public void setDisponible(boolean disponible) { this.disponible = disponible; }
    public Double getLat() { return lat; }
    public void setLat(Double lat) { this.lat = lat; }
    public Double getLng() { return lng; }
    public void setLng(Double lng) { this.lng = lng; }
    public LocalDateTime getDatePosition() { return datePosition; }
    public void setDatePosition(LocalDateTime datePosition) { this.datePosition = datePosition; }
    public LocalDateTime getDateCreation() { return dateCreation; }
}
