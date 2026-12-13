package app;

import model.*;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import service.CalibrationRule;
import service.PlanetariumService;
import service.StandardBlendRuleImpl;
import service.StrictBlendRuleImpl;
import java.util.List;

@SpringBootApplication(scanBasePackages = {"service", "repository"})
@EntityScan(basePackages = "model")
@EnableJpaRepositories(basePackages = "repository")
public class Main {
    public static void main(String[] args) {

        try (ConfigurableApplicationContext ctx = SpringApplication.run(Main.class, args)) {
            PlanetariumService service = ctx.getBean(PlanetariumService.class);

            // 1. Операция 1 (Алгоритм 1): Калибровка кластера Главного купола с записью в БД
            System.out.println("\n[ОПЕРАЦИЯ 1] Верификация оптического сведения кластера (Зал #1) и запись в БД...");
            double tolerance = 2.0;
            CalibrationRule standardRule = new StandardBlendRuleImpl();
            CalibrationProfile.ClusterReport calibReport =
                    service.calibrateHallCluster(1, tolerance, standardRule);

            System.out.println("Порог допустимой погрешности RMS: " + tolerance + " px");
            System.out.println("Готовность кластера: "
                    + (calibReport.isClusterReady ? "ГОТОВ" : "НЕ ГОТОВ (требуется юстировка)"));
            System.out.println("Проекторов, переведённых в статус maintenance в БД: "
                    + calibReport.totalRecalibrationNeeded);
            for (CalibrationProfile.ProjectorResult r : calibReport.projectorResults) {
                System.out.printf("  • Проектор #%d (%s): RMS=%.2f px, MaxDev=%.2f px, Blend=%d px -> [%s]%n",
                        r.idProjector, r.model, r.rmsErrorPx, r.maxDeviationPx, r.blendMaskWidthPx, r.status);
            }

            // 2. Операция 2 (Алгоритм 2): Анализ телеметрии Сеанса #1 из БД и завершение сеанса
            System.out.println("\n" + "-".repeat(76));
            System.out.println("[ОПЕРАЦИЯ 2] Анализ телеметрии Сеанса #1 из СУБД и фиксация итогового статуса...");
            ShowSession.TelemetryStats stats = service.finalizeSessionTelemetry(1, null);
            ShowSession updatedSession = service.findSessionById(1);

            System.out.println("Программа сеанса: «" + updatedSession.getProgram().getTitle()
                    + "» (" + updatedSession.getTotalExpectedFrames() + " кадров)");
            System.out.printf("Инцидентов в БД: %d | Выпавших кадров: %d (%.3f%%)%n",
                    stats.totalIncidents, stats.totalDroppedFrames, stats.droppedFrameRatePercent);
            System.out.printf("Индекс стабильности воспроизведения (FSI): %.2f%% -> %s%n",
                    stats.stabilityIndexPercent, stats.sessionVerdict);
            System.out.println("Обновлённый статус записи show_session #1 в СУБД: " + updatedSession.getStatus());

            // 3. Операция 3 (Алгоритм 3): Валидация медиапрограмм из каталога БД
            System.out.println("\n" + "-".repeat(76));
            System.out.println("[ОПЕРАЦИЯ 3] Аудит целостности медиапакетов программ из таблицы media_program...");
            for (int progId : new int[]{1, 2, 3}) {
                MediaProgram prog = service.findProgramById(progId);
                if (prog != null) {
                    List<String> errors = prog.validateMediaPackage();
                    System.out.printf("  • Программа #%d «%s» (%s): %s%n",
                            prog.getIdProgram(),
                            prog.getTitle(),
                            prog.getDomeMasterFile(),
                            errors.isEmpty() ? "ВАЛИДНА" : "ОШИБКА -> " + errors);
                }
            }

            // 4. Операция 4 (Алгоритм 4): Аппаратный опрос проекторов Зала #1 и Зала #2
            System.out.println("\n" + "-".repeat(76));
            System.out.println("[ОПЕРАЦИЯ 4] Экспресс-диагностика аппаратной готовности проекторов по залам...");
            List<Integer> hall1Faults = service.auditHallProjectorsReadiness(1);
            List<Integer> hall2Faults = service.auditHallProjectorsReadiness(2);
            System.out.println("  • Зал #1 (Главный купол): проблемные ID = "
                    + (hall1Faults.isEmpty() ? "нет (все < 70.0°C)" : hall1Faults));
            System.out.println("  • Зал #2 (Малый купол):   проблемные ID = "
                    + hall2Faults + " (проектор #7 переведён в статус fault при T = 70.0°C)");

            // 5. Полиморфизм иерархии сотрудников SINGLE_TABLE из таблицы employee
            System.out.println("\n" + "-".repeat(76));
            System.out.println("[ООП + JPA] Персонал планетария, загруженный через EmployeeRepository:");
            for (Employee emp : service.findAllEmployees()) {
                System.out.println("  • " + emp + " -> " + emp.performDuty());
            }

            // 6. Вторая стратегия (StrictBlendRuleImpl) на данных БД
            System.out.println("\n" + "-".repeat(76));
            System.out.println("[СТРАТЕГИЯ] Пересчёт сведения Зала #1 по прецизионному правилу StrictBlendRuleImpl:");
            CalibrationProfile.ClusterReport strictReport =
                    service.calibrateHallCluster(1, tolerance, new StrictBlendRuleImpl());
            System.out.println("Проекторов, требующих юстировки при строгом допуске (1.60 px): "
                    + strictReport.totalRecalibrationNeeded);
            System.out.println("=".repeat(76));
        }

    }
}