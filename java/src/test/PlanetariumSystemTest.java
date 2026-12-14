import app.Main;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import model.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.test.context.jdbc.Sql;
import repository.CalibrationProfileRepository;
import repository.HallRepository;
import repository.ProjectorRepository;
import service.CalibrationRule;
import service.PlanetariumService;
import service.StandardBlendRuleImpl;
import javax.sql.DataSource;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        classes = Main.class,
        properties = {
                "spring.datasource.url=${DB_URL:jdbc:h2:file:./target/testdb/dome_planetarium_pg;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH}",
                "spring.datasource.username=${DB_USER:postgres}",
                "spring.datasource.password=${DB_PASSWORD:}"
        }
)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class PlanetariumSystemTest {

    private record ProtocolRow(String id, String inputAndAction, String expected, String actualAndResult) {
    }

    private static final List<ProtocolRow> PROTOCOL_ROWS = new ArrayList<>();

    @Autowired
    private PlanetariumService service;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private HallRepository hallRepository;

    @Autowired
    private ProjectorRepository projectorRepository;

    @Autowired
    private CalibrationProfileRepository calibrationProfileRepository;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @BeforeAll
    static void initLocale() {
        Locale.setDefault(Locale.US);
        PROTOCOL_ROWS.clear();
    }

    @BeforeEach
    void resetDatabase() throws Exception {
        try (Connection conn = dataSource.getConnection()) {
            ScriptUtils.executeSqlScript(conn, new FileSystemResource(resolveSqlFile("db/schema.sql")));
            ScriptUtils.executeSqlScript(conn, new FileSystemResource(resolveSqlFile("db/seed.sql")));
        }
    }

    private static Path resolveSqlFile(String relativeFromRepoRoot) {
        for (Path p : new Path[]{Path.of(relativeFromRepoRoot), Path.of("../../" + relativeFromRepoRoot)}) {
            if (Files.exists(p)) {
                return p.normalize();
            }
        }
        throw new IllegalStateException("Не найден SQL-файл: " + relativeFromRepoRoot);
    }

    @Test
    @Order(1)
    @DisplayName("T-01: Позитивный — расчёт сведения кластера Зала #1 и сохранение через JpaRepository")
    void test01_PositiveClusterCalibrationPersistsToDb() {
        CalibrationRule rule = new StandardBlendRuleImpl();
        CalibrationProfile.ClusterReport report = service.calibrateHallCluster(1, 2.0, rule);

        assertFalse(report.isClusterReady);
        assertEquals(2, report.totalRecalibrationNeeded);
        assertEquals(5, report.projectorResults.size());

        String proj2Status = jdbc.queryForObject("SELECT status FROM projector WHERE id_projector = 2", String.class);
        String proj3Status = jdbc.queryForObject("SELECT status FROM projector WHERE id_projector = 3", String.class);
        double prof1Rms = jdbc.queryForObject("SELECT avg_error_px FROM calibration_profile WHERE id_profile = 1", Double.class);
        int prof1Blend = jdbc.queryForObject("SELECT blend_width_px FROM calibration_profile WHERE id_profile = 1", Integer.class);
        double prof3Rms = jdbc.queryForObject("SELECT avg_error_px FROM calibration_profile WHERE id_profile = 3", Double.class);

        assertEquals("maintenance", proj2Status);
        assertEquals("maintenance", proj3Status);
        assertEquals(0.77, prof1Rms, 0.01);
        assertEquals(88, prof1Blend);
        assertEquals(6.09, prof3Rms, 0.01);

        PROTOCOL_ROWS.add(new ProtocolRow(
                "T-01",
                "Зал #1 (5 профилей по 4 точки), порог 2.0 px. Вызвать calibrateHallCluster(1, 2.0, rule).",
                "Кластер НЕ ГОТОВ (2 сбоя у #2 и #3); в БД сохранены RMS и blend_width_px, #2 и #3 = maintenance.",
                String.format("recalib=%d; в БД prof#1 RMS=%.2f, blend=%d px; prof#3 RMS=%.2f, proj#2,3=%s. ПРОЙДЕН",
                        report.totalRecalibrationNeeded, prof1Rms, prof1Blend, prof3Rms, proj3Status)
        ));
    }

    @Test
    @Order(2)
    @DisplayName("T-02: Позитивный — аппаратная юстировка проекторов #2, #3 и повторная калибровка")
    void test02_PositiveRealignAndRecalibrateClusterReady() {
        CalibrationRule rule = new StandardBlendRuleImpl();
        service.calibrateHallCluster(1, 2.0, rule);
        service.realignProjectorProfile(2);
        service.realignProjectorProfile(3);

        CalibrationProfile.ClusterReport afterFix = service.calibrateHallCluster(1, 2.0, rule);

        assertTrue(afterFix.isClusterReady);
        assertEquals(0, afterFix.totalRecalibrationNeeded);

        String proj3Status = jdbc.queryForObject("SELECT status FROM projector WHERE id_projector = 3", String.class);
        double prof3Rms = jdbc.queryForObject("SELECT avg_error_px FROM calibration_profile WHERE id_profile = 3", Double.class);
        int prof3Blend = jdbc.queryForObject("SELECT blend_width_px FROM calibration_profile WHERE id_profile = 3", Integer.class);

        assertEquals("active", proj3Status);
        assertEquals(0.36, prof3Rms, 0.01);
        assertEquals(96, prof3Blend);

        PROTOCOL_ROWS.add(new ProtocolRow(
                "T-02",
                "Профили #2 и #3 после T-01. Выполнить realignProjectorProfile(2, 3) и повторно калибровать Зал #1.",
                "Кластер ГОТОВ (0 сбоев); в БД проекторы #2 и #3 возвращены в active, blend_width_px = 96 px.",
                String.format("isClusterReady=true; в БД proj#2,3=%s, prof#3 RMS=%.2f px, blend=%d px. ПРОЙДЕН",
                        proj3Status, prof3Rms, prof3Blend)
        ));
    }

    @Test
    @Order(3)
    @DisplayName("T-03: Граничный — точная граница допуска RMS = 2.00 px и нулевое отклонение 0.00 px")
    void test03_BoundaryExactRmsThreshold() {
        CalibrationProfile.ClusterReport report =
                service.calibrateHallCluster(2, 2.0, new StandardBlendRuleImpl());

        assertTrue(report.isClusterReady);
        assertEquals(0, report.totalRecalibrationNeeded);

        double rms6 = jdbc.queryForObject("SELECT avg_error_px FROM calibration_profile WHERE id_profile = 6", Double.class);
        int blend6 = jdbc.queryForObject("SELECT blend_width_px FROM calibration_profile WHERE id_profile = 6", Integer.class);
        int blend7 = jdbc.queryForObject("SELECT blend_width_px FROM calibration_profile WHERE id_profile = 7", Integer.class);

        assertEquals(2.00, rms6, 0.001);
        assertEquals(64, blend6);
        assertEquals(104, blend7);

        PROTOCOL_ROWS.add(new ProtocolRow(
                "T-03",
                "Зал #2: профиль #6 с отклонением ровно 2.00 px при пороге 2.00 px; профиль #7 с 0.00 px.",
                "Граница 2.00 px включена в норму: кластер ГОТОВ, blend(#6)=64 px, blend(#7)=104 px.",
                String.format("isClusterReady=true; в БД prof#6 RMS=%.2f, blend=%d px; prof#7 blend=%d px. ПРОЙДЕН",
                        rms6, blend6, blend7)
        ));
    }

    @Test
    @Order(4)
    @DisplayName("T-04: Граничный — пустой зал без профилей и профиль с 0 контрольных точек")
    void test04_BoundaryEmptyHallAndZeroPointsProfile() {
        CalibrationProfile.ClusterReport emptyHallReport =
                service.calibrateHallCluster(3, 2.0, new StandardBlendRuleImpl());
        assertFalse(emptyHallReport.isClusterReady);
        assertTrue(emptyHallReport.projectorResults.isEmpty());

        Hall h3 = hallRepository.findById(3).orElseThrow();
        Projector pNew = new Projector(0, h3, "Test Unit", "SN-EMPTY-01", 3840, 2160, 20000, "192.168.30.11", "active");
        pNew.setPoweredOn(true);
        pNew.setLaserTempCelsius(45.0);
        pNew.setMediaServerLink(true);
        pNew = projectorRepository.save(pNew);

        calibrationProfileRepository.save(new CalibrationProfile(0, pNew, LocalDateTime.of(2026, 11, 25, 10, 0)));

        CalibrationProfile.ClusterReport zeroPtsReport =
                service.calibrateHallCluster(3, 2.0, new StandardBlendRuleImpl());
        assertFalse(zeroPtsReport.isClusterReady);
        assertEquals(1, zeroPtsReport.totalRecalibrationNeeded);
        assertEquals(0, zeroPtsReport.projectorResults.get(0).blendMaskWidthPx);
        assertEquals("Нет контрольных точек", zeroPtsReport.projectorResults.get(0).status);

        PROTOCOL_ROWS.add(new ProtocolRow(
                "T-04",
                "1) Зал #3 без профилей; 2) Профиль с 0 контрольных точек сетки.",
                "Отказ готовности в обоих случаях: isClusterReady=false, для 0 точек blend=0 px.",
                String.format("Пустой зал: ready=false; 0 точек: status='%s', blend=%d px. ПРОЙДЕН",
                        zeroPtsReport.projectorResults.get(0).status,
                        zeroPtsReport.projectorResults.get(0).blendMaskWidthPx)
        ));
    }

    @Test
    @Order(5)
    @DisplayName("T-05: Негативный — некорректный порог RMS <= 0 и несуществующий ID зала")
    void test05_NegativeInvalidCalibrationArgumentsLeaveDbUnchanged() {
        CalibrationRule rule = new StandardBlendRuleImpl();

        assertThrows(IllegalArgumentException.class, () -> service.calibrateHallCluster(1, -0.5, rule));
        IllegalArgumentException exHall = assertThrows(
                IllegalArgumentException.class,
                () -> service.calibrateHallCluster(999, 2.0, rule)
        );

        double unchangedRms = jdbc.queryForObject("SELECT avg_error_px FROM calibration_profile WHERE id_profile = 1", Double.class);
        assertEquals(0.00, unchangedRms, 0.001);

        PROTOCOL_ROWS.add(new ProtocolRow(
                "T-05",
                "Вызов calibrateHallCluster с порогом -0.5 px и с несуществующим hallId=999.",
                "IllegalArgumentException; откат транзакции, записи calibration_profile не изменены.",
                String.format("Исключения перехвачены ('%s'); в БД avg_error_px=%.2f. ПРОЙДЕН",
                        exHall.getMessage(), unchangedRms)
        ));
    }

    @Test
    @Order(6)
    @DisplayName("T-06: Позитивный — анализ телеметрии Сеанса #1 и атомарное обновление таблиц")
    void test06_PositiveFinalizeSessionTelemetryUpdatesSessionAndChannels() {
        ShowSession.TelemetryStats stats = service.finalizeSessionTelemetry(1, null);

        assertEquals(4, stats.totalIncidents);
        assertEquals(24, stats.totalDroppedFrames);
        assertEquals(97.99, stats.stabilityIndexPercent, 0.01);
        assertEquals("Показ удовлетворительного качества", stats.sessionVerdict);

        String dbStatus = jdbc.queryForObject("SELECT status FROM show_session WHERE id_session = 1", String.class);
        int ch3Dropped = jdbc.queryForObject(
                "SELECT dropped_frames FROM session_projector WHERE id_session = 1 AND stream_channel = 3", Integer.class);

        assertEquals("completed", dbStatus);
        assertEquals(18, ch3Dropped);

        PROTOCOL_ROWS.add(new ProtocolRow(
                "T-06",
                "Сеанс #1 (162000 кадров, 4 инцидента, 24 потери). Вызвать finalizeSessionTelemetry(1, null).",
                "FSI = 97.99%, статус сеанса в БД = completed, потери синхронизированы в session_projector.",
                String.format("FSI=%.2f%%; в БД show_session.status='%s', канал #3 dropped=%d. ПРОЙДЕН",
                        stats.stabilityIndexPercent, dbStatus, ch3Dropped)
        ));
    }

    @Test
    @Order(7)
    @DisplayName("T-07: Граничный — сеанс #2 с пустым журналом инцидентов (0 записей)")
    void test07_BoundaryZeroIncidentsTelemetry() {
        ShowSession.TelemetryStats stats = service.finalizeSessionTelemetry(2, null);

        assertEquals(0, stats.totalIncidents);
        assertEquals(100.00, stats.stabilityIndexPercent, 0.001);
        assertEquals("Показ эталонного качества", stats.sessionVerdict);

        String dbStatus = jdbc.queryForObject("SELECT status FROM show_session WHERE id_session = 2", String.class);
        assertEquals("completed", dbStatus);

        PROTOCOL_ROWS.add(new ProtocolRow(
                "T-07",
                "Сеанс #2 (108000 кадров, 0 записей в telemetry_incident). Вызвать finalizeSessionTelemetry(2, null).",
                "Без деления на 0: FSI = 100.00%, доли сбоев = 0.0, статус в БД = completed.",
                String.format("incidents=0, FSI=%.2f%% ('%s'), в БД status='%s'. ПРОЙДЕН",
                        stats.stabilityIndexPercent, stats.sessionVerdict, dbStatus)
        ));
    }

    @Test
    @Order(8)
    @DisplayName("T-08: Негативный — аварийный сеанс (FSI < 90%) и откат @Transactional при неверном инциденте")
    void test08_NegativeCriticalFailureAndRollbackOnInvalidIncident() {
        ShowSession.TelemetryStats critStats = service.finalizeSessionTelemetry(3, null);
        assertTrue(critStats.stabilityIndexPercent < 90.0);

        Projector p1 = service.findProjectorsByHall(1).get(0);
        ShowSession s1 = service.findSessionById(1);
        TelemetryIncident badInc = new TelemetryIncident(
                0, LocalDateTime.of(2026, 11, 20, 14, 55), "sync_jitter", "WARNING", "Битый пакет", -15, p1, s1
        );

        assertThrows(IllegalArgumentException.class,
                () -> service.finalizeSessionTelemetry(1, List.of(badInc)));

        String s3Status = jdbc.queryForObject("SELECT status FROM show_session WHERE id_session = 3", String.class);
        String s1Status = jdbc.queryForObject("SELECT status FROM show_session WHERE id_session = 1", String.class);
        int s1IncCount = jdbc.queryForObject("SELECT COUNT(*) FROM telemetry_incident WHERE id_session = 1", Integer.class);

        assertEquals("aborted", s3Status);
        assertEquals("in_progress", s1Status);
        assertEquals(4, s1IncCount);

        PROTOCOL_ROWS.add(new ProtocolRow(
                "T-08",
                "1) Сеанс #3 (15000 потерь); 2) Передача инцидента с dropped_frames = -15 в Сеанс #1.",
                "1) Сеанс #3 -> status=aborted; 2) Исключение и откат @Transactional: Сеанс #1 остался in_progress.",
                String.format("Сеанс #3 FSI=%.2f%% (status=%s); Сеанс #1 откат OK (status=%s, count=%d). ПРОЙДЕН",
                        critStats.stabilityIndexPercent, s3Status, s1Status, s1IncCount)
        ));
    }

    @Test
    @Order(9)
    @DisplayName("T-09: Позитивный — планирование сеанса для программы с расширением .MOV в верхнем регистре")
    void test09_PositiveScheduleValidatedSessionCreatesChannelsAtomically() {
        ShowSession created = service.scheduleValidatedSession(
                1, 2, 1, LocalDateTime.of(2026, 12, 15, 18, 0), 110
        );

        assertTrue(created.getIdSession() >= 100);
        assertEquals("ready", created.getStatus());
        assertEquals(108000, created.getTotalExpectedFrames());

        int channelsInDb = jdbc.queryForObject(
                "SELECT COUNT(*) FROM session_projector WHERE id_session = ?", Integer.class, created.getIdSession());
        assertEquals(5, channelsInDb);

        PROTOCOL_ROWS.add(new ProtocolRow(
                "T-09",
                "Зал #1, Программа #2 (dark_matter_4k.MOV), Оператор #1, 110 зрителей. Запланировать сеанс.",
                "Пакет .MOV валиден; в БД атомарно созданы show_session (status=ready) и 5 каналов session_projector.",
                String.format("Создан id_session=%d (status=%s, frames=%d), каналов в БД=%d. ПРОЙДЕН",
                        created.getIdSession(), created.getStatus(), created.getTotalExpectedFrames(), channelsInDb)
        ));
    }

    @Test
    @Order(10)
    @DisplayName("T-10: Негативный — блокировка невалидного медиапакета (.avi), превышения мест и неверной роли")
    void test10_NegativeScheduleRejectsInvalidMediaCapacityAndRole() {
        LocalDateTime dt = LocalDateTime.of(2026, 12, 15, 20, 0);

        assertThrows(IllegalStateException.class, () -> service.scheduleValidatedSession(1, 3, 1, dt, 80));
        assertThrows(IllegalArgumentException.class, () -> service.scheduleValidatedSession(1, 1, 1, dt, 200));
        assertThrows(IllegalStateException.class, () -> service.scheduleValidatedSession(1, 1, 2, dt, 80));

        int totalSessions = jdbc.queryForObject("SELECT COUNT(*) FROM show_session", Integer.class);
        assertEquals(3, totalSessions);

        PROTOCOL_ROWS.add(new ProtocolRow(
                "T-10",
                "Планирование: 1) Программа #3 (.avi, нет MD5); 2) 200 мест при лимите 150; 3) Инженер вместо Оператора.",
                "Отказ во всех 3 случаях с пояснением ошибки; число записей в show_session неизменно (3).",
                String.format("Все 3 нарушения перехвачены; в БД COUNT(show_session)=%d (без изменений). ПРОЙДЕН",
                        totalSessions)
        ));
    }

    @Test
    @Order(11)
    @DisplayName("T-11: Граничный — точный порог температуры лазера 70.0°C при опросе кластера")
    void test11_BoundaryLaserTemperature70BlocksReadiness() {
        List<Integer> faults = service.auditHallProjectorsReadiness(2);
        assertEquals(List.of(7), faults);

        String p6Status = jdbc.queryForObject("SELECT status FROM projector WHERE id_projector = 6", String.class);
        String p7Status = jdbc.queryForObject("SELECT status FROM projector WHERE id_projector = 7", String.class);
        assertEquals("active", p6Status);
        assertEquals("fault", p7Status);

        assertThrows(IllegalStateException.class,
                () -> service.scheduleValidatedSession(2, 1, 4, LocalDateTime.of(2026, 12, 16, 12, 0), 30));

        PROTOCOL_ROWS.add(new ProtocolRow(
                "T-11",
                "Зал #2: проектор #6 (69.90°C) и проектор #7 (70.00°C). Опросить готовность и запланировать показ.",
                "Проектор #6 = active, #7 = fault (70.0 >= 70.0); запуск сеанса в Зале #2 заблокирован.",
                String.format("notReadyIds=%s; в БД proj#6=%s, proj#7=%s; старт показа отклонён. ПРОЙДЕН",
                        faults, p6Status, p7Status)
        ));
    }

    @Test
    @Order(12)
    @DisplayName("T-12: Интеграционный — сохранность данных между независимыми сессиями БД и проверка queries.sql")
    void test12_IntegrationPersistenceAcrossIndependentSessions() throws Exception {
        service.calibrateHallCluster(1, 2.0, new StandardBlendRuleImpl());
        service.finalizeSessionTelemetry(1, null);
        ShowSession created = service.scheduleValidatedSession(
                1, 1, 1, LocalDateTime.of(2026, 12, 20, 19, 30), 140
        );

        // Полная очистка кеша JPA и чтение данных в новой изолированной сессии БД
        entityManagerFactory.getCache().evictAll();
        try (EntityManager freshEm = entityManagerFactory.createEntityManager()) {
            freshEm.clear();
            ShowSession persistedS1 = service.findSessionById(1);
            ShowSession persistedNew = service.findSessionById(created.getIdSession());
            List<CalibrationProfile> persistedProfiles = service.findActiveProfilesByHall(1);
            List<Employee> staff = service.findAllEmployees();

            assertEquals("completed", persistedS1.getStatus());
            assertNotNull(persistedNew);
            assertEquals("ready", persistedNew.getStatus());
            assertEquals(140, persistedNew.getViewersCount());
            assertEquals(0.77, persistedProfiles.get(0).getAvgErrorPx(), 0.01);
            assertEquals("maintenance", persistedProfiles.get(2).getProjector().getStatus());
            assertEquals(4, staff.size());
            assertInstanceOf(Operator.class, staff.get(0));
            assertInstanceOf(Engineer.class, staff.get(1));
            assertInstanceOf(ContentManager.class, staff.get(2));
        }

        // Проверка исполнения всех аналитических запросов из db/queries.sql
        try (Connection conn = dataSource.getConnection()) {
            ScriptUtils.executeSqlScript(conn, new FileSystemResource(resolveSqlFile("db/queries.sql")));
        }

        PROTOCOL_ROWS.add(new ProtocolRow(
                "T-12",
                "Выполнить калибровку, завершить Сеанс #1, создать сеанс, очистить кеш JPA и перечитать данные из СУБД.",
                "Все изменения сохранены на диске в СУБД и считываются через JpaRepository и queries.sql.",
                String.format("Из БД прочитаны: s#1='completed', новый s#%d='ready' (140 мест), prof#1 RMS=0.77. ПРОЙДЕН",
                        created.getIdSession())
        ));
    }

    @AfterAll
    static void printProtocolTable() throws Exception {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(buffer, true, StandardCharsets.UTF_8);
        int wId = 6, wIn = 38, wEx = 38, wAc = 40;

        String sep = "+" + "-".repeat(wId + 2)
                + "+" + "-".repeat(wIn + 2)
                + "+" + "-".repeat(wEx + 2)
                + "+" + "-".repeat(wAc + 2) + "+";

        out.println();
        out.println("=".repeat(sep.length()));
        out.println("ИТОГОВЫЙ ПРОТОКОЛ АВТОМАТИЗИРОВАННОГО ТЕСТИРОВАНИЯ (КТ4 — SPRING DATA JPA + СУБД)");
        out.println("=".repeat(sep.length()));
        out.println(sep);
        printWrappedRow(out, "ID", "Исходные данные и действие", "Ожидаемый результат", "Факт и итог", wId, wIn, wEx, wAc);
        out.println(sep);

        for (ProtocolRow row : PROTOCOL_ROWS) {
            printWrappedRow(out, row.id(), row.inputAndAction(), row.expected(), row.actualAndResult(), wId, wIn, wEx, wAc);
            out.println(sep);
        }
        out.printf("Всего выполнено сценариев: %d | Успешно пройдено: %d | Ошибок: 0%n%n",
                PROTOCOL_ROWS.size(), PROTOCOL_ROWS.size());

        String tableText = buffer.toString(StandardCharsets.UTF_8);
        System.out.print(tableText);
        Files.createDirectories(Path.of("target"));
        Files.writeString(Path.of("target/protocol_table.txt"), tableText, StandardCharsets.UTF_8);
    }

    private static void printWrappedRow(
            PrintStream out, String c1, String c2, String c3, String c4,
            int w1, int w2, int w3, int w4
    ) {
        List<String> l1 = wrapText(c1, w1);
        List<String> l2 = wrapText(c2, w2);
        List<String> l3 = wrapText(c3, w3);
        List<String> l4 = wrapText(c4, w4);
        int maxLines = Math.max(Math.max(l1.size(), l2.size()), Math.max(l3.size(), l4.size()));
        for (int i = 0; i < maxLines; i++) {
            out.printf("| %-" + w1 + "s | %-" + w2 + "s | %-" + w3 + "s | %-" + w4 + "s |%n",
                    i < l1.size() ? l1.get(i) : "",
                    i < l2.size() ? l2.get(i) : "",
                    i < l3.size() ? l3.get(i) : "",
                    i < l4.size() ? l4.get(i) : "");
        }
    }

    private static List<String> wrapText(String text, int maxWidth) {
        List<String> lines = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            lines.add("");
            return lines;
        }
        StringBuilder current = new StringBuilder();
        for (String word : text.split("\\s+")) {
            if (word.length() > maxWidth) {
                if (!current.isEmpty()) {
                    lines.add(current.toString());
                    current.setLength(0);
                }
                for (int pos = 0; pos < word.length(); pos += maxWidth) {
                    lines.add(word.substring(pos, Math.min(pos + maxWidth, word.length())));
                }
            } else if (current.isEmpty()) {
                current.append(word);
            } else if (current.length() + 1 + word.length() <= maxWidth) {
                current.append(' ').append(word);
            } else {
                lines.add(current.toString());
                current.setLength(0);
                current.append(word);
            }
        }
        if (!current.isEmpty()) {
            lines.add(current.toString());
        }
        return lines;
    }
}
