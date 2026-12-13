package model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "show_session")
@Getter
@Setter
@NoArgsConstructor
public class ShowSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_session")
    private int idSession;

    @Column(name = "scheduled_time", nullable = false)
    private LocalDateTime scheduledTime;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "id_hall", nullable = false)
    private Hall hall;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "id_program", nullable = false)
    private MediaProgram program;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "id_employee", nullable = false)
    private Employee responsibleEmployee;

    @Column(name = "viewers_count", nullable = false)
    private int viewersCount;

    @Column(name = "status", nullable = false, length = 30)
    private String status;

    @Column(name = "total_expected_frames", nullable = false)
    private int totalExpectedFrames;

    @OneToMany(mappedBy = "session", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SessionProjector> sessionProjectors = new ArrayList<>();

    @OneToMany(mappedBy = "session", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<TelemetryIncident> incidents = new ArrayList<>();

    public ShowSession(
            int idSession,
            LocalDateTime scheduledTime,
            Hall hall,
            MediaProgram program,
            Employee responsibleEmployee,
            int viewersCount,
            String status
    ) {
        this.idSession = idSession;
        this.scheduledTime = scheduledTime;
        this.hall = hall;
        this.program = program;
        this.responsibleEmployee = responsibleEmployee;
        this.viewersCount = viewersCount;
        this.status = status;
        this.totalExpectedFrames = program != null ? program.getTotalExpectedFrames() : 0;
    }

    public static class TelemetryStats {

        public final int totalIncidents;
        public final int totalDroppedFrames;
        public final double droppedFrameRatePercent;
        public final double stabilityIndexPercent;
        public final int hwIssuesCount;
        public final int syncJitterCount;
        public final int swErrorsCount;
        public final double hwIssuesRatio;
        public final double syncJitterRatio;
        public final double swErrorsRatio;
        public final String sessionVerdict;

        public TelemetryStats(
                int totalIncidents,
                int totalDroppedFrames,
                double droppedFrameRatePercent,
                double stabilityIndexPercent,
                int hwIssuesCount,
                int syncJitterCount,
                int swErrorsCount,
                double hwIssuesRatio,
                double syncJitterRatio,
                double swErrorsRatio,
                String sessionVerdict
        ) {
            this.totalIncidents = totalIncidents;
            this.totalDroppedFrames = totalDroppedFrames;
            this.droppedFrameRatePercent = droppedFrameRatePercent;
            this.stabilityIndexPercent = stabilityIndexPercent;
            this.hwIssuesCount = hwIssuesCount;
            this.syncJitterCount = syncJitterCount;
            this.swErrorsCount = swErrorsCount;
            this.hwIssuesRatio = hwIssuesRatio;
            this.syncJitterRatio = syncJitterRatio;
            this.swErrorsRatio = swErrorsRatio;
            this.sessionVerdict = sessionVerdict;
        }

    }

    /**
     * Алгоритм 2: Статистический анализ телеметрии и показателей качества сеанса.
     * Временная сложность: O(K), где K — количество записей в журнале инцидентов.
     * Ёмкостная сложность: O(1) — агрегация метрик в объект фиксированного размера.
     */
    public TelemetryStats analyzeSessionTelemetry(List<TelemetryIncident> incidents) {
        if (incidents == null) {
            incidents = Collections.emptyList();
        }

        if (this.totalExpectedFrames <= 0) {
            return new TelemetryStats(
                    0, 0, 0.0, 0.0, 0, 0, 0,
                    0.0, 0.0, 0.0,
                    "Некорректная длительность сеанса"
            );
        }

        int hwOverheatCount = 0;
        int syncJitterCount = 0;
        int decoderErrCount = 0;
        int totalDropped = 0;

        for (TelemetryIncident inc : incidents) {
            totalDropped += inc.getDroppedFrames();
            switch (inc.getIncidentType().toLowerCase()) {
                case "thermal_warning" -> hwOverheatCount++;
                case "sync_jitter" -> syncJitterCount++;
                default -> decoderErrCount++;
            }
        }

        int total = incidents.size();

        double hwRatio = total > 0 ? Math.round(hwOverheatCount * 1000.0 / total) / 1000.0 : 0.0;
        double syncRatio = total > 0 ? Math.round(syncJitterCount * 1000.0 / total) / 1000.0 : 0.0;
        double swRatio = total > 0 ? Math.round(decoderErrCount * 1000.0 / total) / 1000.0 : 0.0;

        double droppedRate = Math.round(totalDropped * 100.0 / totalExpectedFrames * 1000.0) / 1000.0;
        double stabilityIndex = Math.max(0.0,
                Math.round((100.0 - droppedRate - total * 0.5) * 100.0) / 100.0);

        String verdict = stabilityIndex >= 98.0 ? "Показ эталонного качества"
                : stabilityIndex >= 90.0 ? "Показ удовлетворительного качества"
                : "Сеанс с критическими сбоями";

        return new TelemetryStats(
                total,
                totalDropped,
                droppedRate,
                stabilityIndex,
                hwOverheatCount,
                syncJitterCount,
                decoderErrCount,
                hwRatio,
                syncRatio,
                swRatio,
                verdict
        );
    }

}
