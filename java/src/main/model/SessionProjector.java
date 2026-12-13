package model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "session_projector",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_session_profile", columnNames = {"id_session", "id_profile"}),
                @UniqueConstraint(name = "uq_session_channel", columnNames = {"id_session", "stream_channel"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SessionProjector {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private int id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_session", nullable = false)
    private ShowSession session;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "id_profile", nullable = false)
    private CalibrationProfile profile;

    @Column(name = "stream_channel", nullable = false)
    private int streamChannel;

    @Column(name = "rendering_load_percent", nullable = false)
    private double renderingLoadPercent;

    @Column(name = "dropped_frames", nullable = false)
    private int droppedFrames;

}
