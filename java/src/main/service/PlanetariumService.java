package service;

import lombok.RequiredArgsConstructor;
import model.*;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import repository.*;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class PlanetariumService {

    private static final Set<String> ALLOWED_INCIDENT_TYPES = Set.of("thermal_warning", "sync_jitter", "decoder_error");

    private final HallRepository hallRepository;
    private final ProjectorRepository projectorRepository;
    private final MediaProgramRepository mediaProgramRepository;
    private final EmployeeRepository employeeRepository;
    private final CalibrationProfileRepository calibrationProfileRepository;
    private final ShowSessionRepository showSessionRepository;
    private final SessionProjectorRepository sessionProjectorRepository;
    private final TelemetryIncidentRepository telemetryIncidentRepository;

    /**
     * Операция 1 (Алгоритм 1): Верификация оптического сведения кластера зала
     * и атомарное сохранение RMS, ширины сшивки и статуса проекторов в БД.
     */
    @Transactional
    public CalibrationProfile.ClusterReport calibrateHallCluster(
            int hallId,
            double toleranceThreshold,
            CalibrationRule rule
    ) {
        if (toleranceThreshold <= 0) {
            throw new IllegalArgumentException("Допустимый порог RMS должен быть положительным числом (> 0)");
        }
        if (!hallRepository.existsById(hallId)) {
            throw new IllegalArgumentException("Купольный зал с ID=" + hallId + " не найден в БД");
        }

        List<CalibrationProfile> profiles =
                calibrationProfileRepository.findByProjector_Hall_IdHallAndActiveTrueOrderByProjector_IdProjectorAsc(hallId);

        CalibrationProfile.ClusterReport report =
                CalibrationProfile.verifyClusterCalibration(profiles, toleranceThreshold, rule);

        Map<Integer, CalibrationProfile.ProjectorResult> resultByProj = new HashMap<>();
        for (CalibrationProfile.ProjectorResult r : report.projectorResults) {
            resultByProj.put(r.idProjector, r);
        }

        for (CalibrationProfile cp : profiles) {
            CalibrationProfile.ProjectorResult r = resultByProj.get(cp.getProjector().getIdProjector());
            if (r != null) {
                cp.setMeshPointsCount(r.pointsChecked);
                cp.setAvgErrorPx(r.rmsErrorPx);
                cp.setBlendWidthPx(r.blendMaskWidthPx);
                cp.getProjector().setStatus(r.recalibrationNeeded ? "maintenance" : "active");
                projectorRepository.save(cp.getProjector());
                calibrationProfileRepository.save(cp);
            }
        }

        return report;
    }

    /**
     * Операция 2 (Алгоритм 2): Регистрация новых инцидентов телеметрии, расчёт индекса стабильности FSI,
     * синхронизация потерь кадров по каналам и атомарное завершение сеанса.
     */
    @Transactional
    public ShowSession.TelemetryStats finalizeSessionTelemetry(
            int sessionId,
            List<TelemetryIncident> additionalIncidents
    ) {
        ShowSession session = showSessionRepository.findById(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Сеанс с ID=" + sessionId + " не найден в БД"));

        if ("cancelled".equalsIgnoreCase(session.getStatus())) {
            throw new IllegalStateException("Невозможно сформировать телеметрию для отменённого сеанса ID=" + sessionId);
        }

        if (additionalIncidents != null) {
            for (TelemetryIncident inc : additionalIncidents) {
                if (inc.getDroppedFrames() < 0) {
                    throw new IllegalArgumentException("Число выпавших кадров не может быть отрицательным");
                }
                if (inc.getIncidentType() == null || !ALLOWED_INCIDENT_TYPES.contains(inc.getIncidentType().toLowerCase())) {
                    throw new IllegalArgumentException("Недопустимый тип инцидента телеметрии: " + inc.getIncidentType());
                }
                Projector proj = projectorRepository.findById(inc.getProjector().getIdProjector())
                        .orElseThrow(() -> new IllegalArgumentException("Проектор не найден"));

                telemetryIncidentRepository.save(new TelemetryIncident(
                        0,
                        inc.getIncidentTime(),
                        inc.getIncidentType().toLowerCase(),
                        inc.getSeverity(),
                        inc.getDescription(),
                        inc.getDroppedFrames(),
                        proj,
                        session
                ));
            }
        }

        List<TelemetryIncident> allIncidents =
                telemetryIncidentRepository.findBySession_IdSessionOrderByIdIncidentAsc(sessionId);

        ShowSession.TelemetryStats stats = session.analyzeSessionTelemetry(allIncidents);

        Map<Integer, Integer> droppedByProjector = new HashMap<>();
        for (TelemetryIncident ti : allIncidents) {
            droppedByProjector.merge(ti.getProjector().getIdProjector(), ti.getDroppedFrames(), Integer::sum);
        }

        List<SessionProjector> channels =
                sessionProjectorRepository.findBySession_IdSessionOrderByStreamChannelAsc(sessionId);
        for (SessionProjector sp : channels) {
            int projId = sp.getProfile().getProjector().getIdProjector();
            sp.setDroppedFrames(droppedByProjector.getOrDefault(projId, 0));
            sessionProjectorRepository.save(sp);
        }

        session.setStatus(stats.stabilityIndexPercent >= 90.0 ? "completed" : "aborted");
        showSessionRepository.save(session);

        return stats;
    }

    /**
     * Операция 3 (Алгоритмы 3 и 4): Валидация медиапакета, контроль вместимости зала,
     * роли оператора и готовности проекторов с атомарным планированием сеанса и каналов M:N.
     */
    @Transactional
    public ShowSession scheduleValidatedSession(
            int hallId,
            int programId,
            int operatorId,
            LocalDateTime scheduledTime,
            int viewersCount
    ) {
        Hall hall = hallRepository.findById(hallId)
                .orElseThrow(() -> new IllegalArgumentException("Зал с ID=" + hallId + " не найден"));

        if (viewersCount < 0 || viewersCount > hall.getCapacity()) {
            throw new IllegalArgumentException(
                    "Некорректное число зрителей (" + viewersCount + "): допустимо от 0 до " + hall.getCapacity());
        }

        MediaProgram program = mediaProgramRepository.findById(programId)
                .orElseThrow(() -> new IllegalArgumentException("Медиапрограмма с ID=" + programId + " не найдена"));

        List<String> mediaErrors = program.validateMediaPackage();
        if (!mediaErrors.isEmpty()) {
            throw new IllegalStateException("Отказ планирования: медиапакет невалиден — " + String.join("; ", mediaErrors));
        }

        Employee employee = employeeRepository.findById(operatorId)
                .orElseThrow(() -> new IllegalArgumentException("Сотрудник с ID=" + operatorId + " не найден"));
        if (!(employee instanceof Operator)) {
            throw new IllegalStateException("Ответственным за показ может быть только сотрудник роли Operator");
        }

        List<Projector> projectors = projectorRepository.findByHall_IdHallOrderByIdProjectorAsc(hallId);
        if (projectors.isEmpty()) {
            throw new IllegalStateException("В зале ID=" + hallId + " не зарегистрировано ни одного проектора");
        }

        List<Integer> notReady = Projector.checkProjectorsReadiness(projectors);
        if (!notReady.isEmpty()) {
            throw new IllegalStateException("Кластер проекторов не готов к показу, проблемные ID: " + notReady);
        }

        ShowSession savedSession = showSessionRepository.save(
                new ShowSession(0, scheduledTime, hall, program, employee, viewersCount, "ready")
        );

        List<CalibrationProfile> activeProfiles =
                calibrationProfileRepository.findByProjector_Hall_IdHallAndActiveTrueOrderByProjector_IdProjectorAsc(hallId);

        int channel = 1;
        for (CalibrationProfile cp : activeProfiles) {
            sessionProjectorRepository.save(new SessionProjector(0, savedSession, cp, channel++, 70.0, 0));
        }

        return savedSession;
    }

    /**
     * Операция 4 (Алгоритм 4): Экспресс-аудит аппаратной готовности проекторов зала
     * с фиксацией статуса fault для перегретых (>= 70.0 C) или отключённых проекторов.
     */
    @Transactional
    public List<Integer> auditHallProjectorsReadiness(int hallId) {
        if (!hallRepository.existsById(hallId)) {
            throw new IllegalArgumentException("Зал с ID=" + hallId + " не найден");
        }

        List<Projector> projectors = projectorRepository.findByHall_IdHallOrderByIdProjectorAsc(hallId);
        List<Integer> notReadyIds = Projector.checkProjectorsReadiness(projectors);
        Set<Integer> faultSet = new HashSet<>(notReadyIds);

        for (Projector p : projectors) {
            if (faultSet.contains(p.getIdProjector())) {
                p.setStatus("fault");
                projectorRepository.save(p);
            } else if ("fault".equals(p.getStatus())) {
                p.setStatus("active");
                projectorRepository.save(p);
            }
        }
        return notReadyIds;
    }

    /**
     * Аппаратная юстировка конкретного профиля проектора инженером.
     */
    @Transactional
    public void realignProjectorProfile(int profileId) {
        CalibrationProfile cp = calibrationProfileRepository.findById(profileId)
                .orElseThrow(() -> new IllegalArgumentException("Профиль ID=" + profileId + " не найден"));
        for (CalibrationGridPoint gp : cp.getGridPoints()) {
            gp.setActualX(gp.getTargetX() + 0.3);
            gp.setActualY(gp.getTargetY() + 0.2);
        }
        cp.getProjector().setStatus("active");
        projectorRepository.save(cp.getProjector());
        calibrationProfileRepository.save(cp);
    }

    @Transactional(readOnly = true)
    public ShowSession findSessionById(int sessionId) {
        return showSessionRepository.findById(sessionId).orElse(null);
    }

    @Transactional(readOnly = true)
    public MediaProgram findProgramById(int programId) {
        return mediaProgramRepository.findById(programId).orElse(null);
    }

    @Transactional(readOnly = true)
    public List<Projector> findProjectorsByHall(int hallId) {
        return projectorRepository.findByHall_IdHallOrderByIdProjectorAsc(hallId);
    }

    @Transactional(readOnly = true)
    public List<CalibrationProfile> findActiveProfilesByHall(int hallId) {
        return calibrationProfileRepository.findByProjector_Hall_IdHallAndActiveTrueOrderByProjector_IdProjectorAsc(hallId);
    }

    @Transactional(readOnly = true)
    public List<Employee> findAllEmployees() {
        return employeeRepository.findAll(Sort.by("idEmployee"));
    }
}