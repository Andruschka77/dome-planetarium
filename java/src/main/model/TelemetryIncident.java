package model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalDateTime;

@Entity
@Table(name = "telemetry_incident")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class TelemetryIncident {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_incident")
    private int idIncident;

    @Column(name = "incident_time", nullable = false)
    private LocalDateTime incidentTime;

    @Column(name = "incident_type", nullable = false, length = 40)
    private String incidentType;

    @Column(name = "severity", nullable = false, length = 20)
    private String severity;

    @Column(name = "description", nullable = false, length = 500)
    private String description;

    @Column(name = "dropped_frames", nullable = false)
    private int droppedFrames;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "id_projector", nullable = false)
    private Projector projector;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_session", nullable = false)
    private ShowSession session;

}