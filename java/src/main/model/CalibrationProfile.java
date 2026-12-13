package model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import service.CalibrationRule;
import service.StandardBlendRuleImpl;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "calibration_profile")
@Getter
@Setter
@NoArgsConstructor
public class CalibrationProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_profile")
    private int idProfile;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "id_projector", nullable = false)
    private Projector projector;

    @Column(name = "calibration_date", nullable = false)
    private LocalDateTime calibrationDate;

    @Column(name = "mesh_points_count", nullable = false)
    private int meshPointsCount;

    @Column(name = "blend_width_px", nullable = false)
    private int blendWidthPx;

    @Column(name = "avg_error_px", nullable = false)
    private double avgErrorPx;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @OneToMany(mappedBy = "profile", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("pointIndex ASC")
    private List<CalibrationGridPoint> gridPoints = new ArrayList<>();

    public CalibrationProfile(int idProfile, Projector projector, LocalDateTime calibrationDate) {
        this.idProfile = idProfile;
        this.projector = projector;
        this.calibrationDate = calibrationDate;
        this.gridPoints = new ArrayList<>();
        this.active = true;
    }

    public void addGridPoint(CalibrationGridPoint pt) {
        pt.setProfile(this);
        gridPoints.add(pt);
        this.meshPointsCount = gridPoints.size();
    }

    public static class ProjectorResult {

        public final int idProjector;
        public final String model;
        public final int pointsChecked;
        public final double rmsErrorPx;
        public final double maxDeviationPx;
        public final int blendMaskWidthPx;
        public final String status;
        public final boolean recalibrationNeeded;

        public ProjectorResult(
                int idProjector,
                String model,
                int pointsChecked,
                double rmsErrorPx,
                double maxDeviationPx,
                int blendMaskWidthPx,
                String status,
                boolean recalibrationNeeded
        ) {
            this.idProjector = idProjector;
            this.model = model;
            this.pointsChecked = pointsChecked;
            this.rmsErrorPx = rmsErrorPx;
            this.maxDeviationPx = maxDeviationPx;
            this.blendMaskWidthPx = blendMaskWidthPx;
            this.status = status;
            this.recalibrationNeeded = recalibrationNeeded;
        }

    }

    public static class ClusterReport {

        public final List<ProjectorResult> projectorResults;
        public final boolean isClusterReady;
        public final int totalRecalibrationNeeded;

        public ClusterReport(
                List<ProjectorResult> projectorResults,
                boolean isClusterReady,
                int totalRecalibrationNeeded
        ) {
            this.projectorResults = projectorResults;
            this.isClusterReady = isClusterReady;
            this.totalRecalibrationNeeded = totalRecalibrationNeeded;
        }

    }

    /**
     * Алгоритм 1: Проверка оптического сведения кластера проекторов и расчёт параметров коррекции.
     * Временная сложность: O(N * M), где N — число проекторов, M — число контрольных точек сетки.
     * Ёмкостная сложность: O(N) для формирования отчёта по кластеру.
     */
    public static ClusterReport verifyClusterCalibration(
            List<CalibrationProfile> profiles,
            double toleranceThreshold,
            CalibrationRule rule
    ) {
        if (profiles == null) {
            profiles = Collections.emptyList();
        }
        if (rule == null) {
            rule = new StandardBlendRuleImpl();
        }
        if (profiles.isEmpty()) {
            return new ClusterReport(Collections.emptyList(), false, 0);
        }

        List<ProjectorResult> results = new ArrayList<>();
        int totalRecalibrationNeeded = 0;
        boolean isClusterReady = true;

        for (CalibrationProfile profile : profiles) {
            List<CalibrationGridPoint> points = profile.getGridPoints() != null
                    ? profile.getGridPoints()
                    : Collections.emptyList();
            double sumSquaredError = 0.0;
            double maxDeviation = 0.0;
            int pointsCount = points.size();

            for (CalibrationGridPoint pt : points) {
                double dx = pt.getActualX() - pt.getTargetX();
                double dy = pt.getActualY() - pt.getTargetY();
                double dist = Math.sqrt(dx * dx + dy * dy);
                sumSquaredError += dist * dist;
                if (dist > maxDeviation) {
                    maxDeviation = dist;
                }
            }

            double rmsError = pointsCount > 0 ? Math.sqrt(sumSquaredError / pointsCount) : 0.0;
            boolean needsRecalib = (pointsCount == 0) || (rmsError > toleranceThreshold);
            int blendWidth = (pointsCount == 0) ? 0 : rule.calculateBlendWidth(rmsError, toleranceThreshold);

            if (needsRecalib) {
                totalRecalibrationNeeded++;
                isClusterReady = false;
            }

            String statusLabel = (pointsCount == 0)
                    ? "Нет контрольных точек"
                    : (needsRecalib ? "Требуется юстировка" : "В норме");

            results.add(new ProjectorResult(
                    profile.getProjector().getIdProjector(),
                    profile.getProjector().getModel(),
                    pointsCount,
                    Math.round(rmsError * 100.0) / 100.0,
                    Math.round(maxDeviation * 100.0) / 100.0,
                    blendWidth,
                    statusLabel,
                    needsRecalib
            ));
        }

        return new ClusterReport(results, isClusterReady, totalRecalibrationNeeded);
    }

}