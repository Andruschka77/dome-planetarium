-- Проверочные SQL-запросы для контроля состояния БД и результатов операций

-- 1. Проверка аппаратной готовности проекторов по залам (к Операции 4: checkProjectorsReadiness)
SELECT
    h.name AS hall_name,
    p.id_projector,
    p.model,
    p.serial_number,
    p.status,
    p.is_powered_on,
    p.laser_temp_celsius,
    p.media_server_link,
    CASE
        WHEN p.is_powered_on AND p.laser_temp_celsius < 70.00 AND p.media_server_link
        THEN 'READY'
        ELSE 'NOT_READY'
    END AS readiness_verdict
FROM projector p
JOIN hall h ON h.id_hall = p.id_hall
ORDER BY p.id_hall, p.id_projector;

-- 2. Проверка активных профилей калибровки и расчётного RMS по точкам сетки (к Алгоритму 1)
SELECT
    cp.id_profile,
    p.id_projector,
    p.model,
    p.status AS projector_status,
    cp.mesh_points_count,
    cp.avg_error_px AS saved_rms_px,
    ROUND(CAST(SQRT(AVG(POWER(gp.actual_x - gp.target_x, 2) + POWER(gp.actual_y - gp.target_y, 2))) AS NUMERIC), 2) AS sql_computed_rms_px,
    cp.blend_width_px,
    cp.is_active
FROM calibration_profile cp
JOIN projector p ON p.id_projector = cp.id_projector
LEFT JOIN calibration_grid_point gp ON gp.id_profile = cp.id_profile
WHERE cp.is_active = TRUE
GROUP BY cp.id_profile, p.id_projector, p.model, p.status, cp.mesh_points_count, cp.avg_error_px, cp.blend_width_px, cp.is_active
ORDER BY cp.id_profile;

-- 3. Аудит целостности медиапакетов в каталоге программ (к Операции 3: validateMediaPackage)
SELECT
    id_program,
    title,
    dome_format,
    duration_sec * target_fps AS expected_frames,
    dome_master_file,
    audio_file,
    scenario_file,
    CASE
        WHEN dome_master_file IS NOT NULL
         AND (LOWER(dome_master_file) LIKE '%.mp4' OR LOWER(dome_master_file) LIKE '%.mov')
         AND audio_file IS NOT NULL
         AND scenario_file IS NOT NULL
         AND file_checksum IS NOT NULL
        THEN 'VALID'
        ELSE 'INVALID'
    END AS package_validation_status
FROM media_program
ORDER BY id_program;

-- 4. Сводная ведомость сеансов, операторов и агрегированной телеметрии (к Алгоритму 2)
SELECT
    s.id_session,
    s.scheduled_time,
    h.name AS hall_name,
    mp.title AS program_title,
    e.full_name AS operator_name,
    s.status AS session_status,
    s.total_expected_frames,
    COUNT(ti.id_incident) AS total_incidents,
    COALESCE(SUM(ti.dropped_frames), 0) AS total_dropped_frames,
    ROUND(
        GREATEST(
            0.00,
            100.00
            - (COALESCE(SUM(ti.dropped_frames), 0) * 100.0 / s.total_expected_frames)
            - (COUNT(ti.id_incident) * 0.5)
        ),
        2
    ) AS calculated_fsi_percent
FROM show_session s
JOIN hall h ON h.id_hall = s.id_hall
JOIN media_program mp ON mp.id_program = s.id_program
JOIN employee e ON e.id_employee = s.id_employee
LEFT JOIN telemetry_incident ti ON ti.id_session = s.id_session
GROUP BY s.id_session, s.scheduled_time, h.name, mp.title, e.full_name, s.status, s.total_expected_frames
ORDER BY s.id_session;

-- 5. Детализация потерь кадров по проекционным каналам сеанса (связующая таблица M:N)
SELECT
    sp.id_session,
    sp.stream_channel,
    p.id_projector,
    p.model,
    cp.id_profile,
    cp.blend_width_px,
    sp.rendering_load_percent,
    sp.dropped_frames
FROM session_projector sp
JOIN calibration_profile cp ON cp.id_profile = sp.id_profile
JOIN projector p ON p.id_projector = cp.id_projector
ORDER BY sp.id_session, sp.stream_channel;
