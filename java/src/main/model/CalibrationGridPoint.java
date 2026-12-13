package model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "calibration_grid_point",
        uniqueConstraints = @UniqueConstraint(name = "uq_profile_point_index", columnNames = {"id_profile", "point_index"})
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CalibrationGridPoint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_grid_point")
    private int idGridPoint;

    @Column(name = "point_index", nullable = false)
    private int pointIndex;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_profile", nullable = false)
    private CalibrationProfile profile;

    @Column(name = "target_x", nullable = false)
    private double targetX;

    @Column(name = "target_y", nullable = false)
    private double targetY;

    @Column(name = "actual_x", nullable = false)
    private double actualX;

    @Column(name = "actual_y", nullable = false)
    private double actualY;

}