-- Демонстрационные и тестовые данные системы управления купольным планетарием

-- 1. Залы планетария (включая тестовый малый купол и пустой лабораторный стенд)
INSERT INTO hall (id_hall, name, dome_diameter, surface_type, capacity, address) VALUES
(1, 'Главный звёздный купол',     23.00, 'перфорированный алюминий', 150, 'г. Москва, ул. Садовая-Кудринская, д. 5'),
(2, 'Малый академический купол',  12.50, 'фибергласс матовый',        50, 'г. Москва, пр-т Вернадского, д. 78'),
(3, 'Лабораторный стенд юстировки', 6.00, 'композитный экран',        15, 'г. Москва, ул. Стромынка, д. 20');

-- 2. Полнокупольные медиапрограммы (валидные + невалидный черновик для негативных тестов)
INSERT INTO media_program (id_program, title, duration_sec, dome_format, target_fps, file_checksum, dome_master_file, audio_file, scenario_file) VALUES
(1, 'Эволюция Вселенной',         2700, 'Dome Master 8K', 60, 'd41d8cd98f00b204e9800998ecf8427e', 'cosmos_evolution_8k.mp4', 'soundtrack_7_1.wav',   'timeline_script.json'),
(2, 'Тайны тёмной материи',       1800, 'Dome Master 4K', 60, '9e107d9d372bb6826bd81d3542a419d6', 'dark_matter_4k.MOV',      'dark_matter_5_1.wav', 'dark_matter_cue.json'),
(3, 'Тестовый рендер туманности', 1200, 'Fisheye 4K',     30, NULL,                               'nebula_draft.avi',        'nebula_stereo.wav',   NULL);

-- 3. Персонал планетария (операторы, инженер, контент-менеджер)
INSERT INTO employee (id_employee, full_name, role, phone) VALUES
(1, 'Иванов Иван Иванович',     'operator',        '+7-999-100-00-01'),
(2, 'Петров Пётр Петрович',     'engineer',        '+7-999-100-00-02'),
(3, 'Сидорова Анна Викторовна', 'content_manager', '+7-999-100-00-03'),
(4, 'Смирнов Алексей Дмитриевич', 'operator',      '+7-999-100-00-04');

-- 4. Проекторы:
--    Зал 1 (ID 1..5): штатный кластер из 5 проекторов (у #3 оптический дрейф по точкам сетки).
--    Зал 2 (ID 6..7): граничные случаи температуры лазера (69.90 C — норма, 70.00 C — порог отсечки).
INSERT INTO projector (id_projector, id_hall, model, serial_number, resolution_width, resolution_height, max_lumens, ip_address, status, is_powered_on, laser_temp_celsius, media_server_link) VALUES
(1, 1, 'Barco F80-4K9 (Зенит)',   'SN-F80-001', 3840, 2160, 30000, '192.168.10.11', 'active', TRUE, 58.00, TRUE),
(2, 1, 'Barco F80-4K9 (Север)',   'SN-F80-002', 3840, 2160, 30000, '192.168.10.12', 'active', TRUE, 61.00, TRUE),
(3, 1, 'Barco F80-4K9 (Восток)',  'SN-F80-003', 3840, 2160, 30000, '192.168.10.13', 'active', TRUE, 68.50, TRUE),
(4, 1, 'Barco F80-4K9 (Юг)',      'SN-F80-004', 3840, 2160, 30000, '192.168.10.14', 'active', TRUE, 59.00, TRUE),
(5, 1, 'Barco F80-4K9 (Запад)',   'SN-F80-005', 3840, 2160, 30000, '192.168.10.15', 'active', TRUE, 62.00, TRUE),
(6, 2, 'Christie Griffyn 4K32 (Север-М)', 'SN-CG4-006', 3840, 2160, 32000, '192.168.20.11', 'active', TRUE, 69.90, TRUE),
(7, 2, 'Christie Griffyn 4K32 (Юг-М)',    'SN-CG4-007', 3840, 2160, 32000, '192.168.20.12', 'active', TRUE, 70.00, TRUE);

-- 5. Профили калибровки (исходные замеры до пересчёта алгоритмом 1)
INSERT INTO calibration_profile (id_profile, id_projector, calibration_date, mesh_points_count, blend_width_px, avg_error_px, is_active) VALUES
(1, 1, '2026-11-20 09:00:00', 4, 0, 0.00, TRUE),
(2, 2, '2026-11-20 09:05:00', 4, 0, 0.00, TRUE),
(3, 3, '2026-11-20 09:10:00', 4, 0, 0.00, TRUE),
(4, 4, '2026-11-20 09:15:00', 4, 0, 0.00, TRUE),
(5, 5, '2026-11-20 09:20:00', 4, 0, 0.00, TRUE),
(6, 6, '2026-11-21 10:00:00', 4, 0, 0.00, TRUE),
(7, 7, '2026-11-21 10:05:00', 4, 0, 0.00, TRUE);

-- 6. Контрольные точки калибровочных сеток:
--    Профили 1..5 (Зал 1): 20 точек, у профиля #3 превышен допуск RMS (6.01 px > 2.00 px).
--    Профиль 6 (Зал 2): точная верхняя граница допуска RMS = 2.00 px.
--    Профиль 7 (Зал 2): идеальное сведение RMS = 0.00 px.
INSERT INTO calibration_grid_point (id_grid_point, id_profile, point_index, target_x, target_y, actual_x, actual_y) VALUES
(1,  1, 1, 1920.0, 1080.0, 1920.2, 1080.1),
(2,  1, 2, 1500.0,  800.0, 1500.8,  800.4),
(3,  1, 3, 2340.0,  800.0, 2340.5,  800.3),
(4,  1, 4, 1920.0, 1400.0, 1920.6, 1400.9),

(5,  2, 1, 1920.0, 1080.0, 1921.1, 1081.3),
(6,  2, 2, 1500.0,  800.0, 1501.9,  801.5),
(7,  2, 3, 2340.0,  800.0, 2341.2,  801.0),
(8,  2, 4, 1920.0, 1400.0, 1921.4, 1401.8),

(9,  3, 1, 1920.0, 1080.0, 1923.8, 1084.2),
(10, 3, 2, 1500.0,  800.0, 1504.5,  804.1),
(11, 3, 3, 2340.0,  800.0, 2345.1,  803.9),
(12, 3, 4, 1920.0, 1400.0, 1924.0, 1404.7),

(13, 4, 1, 1920.0, 1080.0, 1920.3, 1080.2),
(14, 4, 2, 1500.0,  800.0, 1500.4,  800.2),
(15, 4, 3, 2340.0,  800.0, 2340.6,  800.5),
(16, 4, 4, 1920.0, 1400.0, 1920.5, 1400.3),

(17, 5, 1, 1920.0, 1080.0, 1920.7, 1080.8),
(18, 5, 2, 1500.0,  800.0, 1501.0,  800.9),
(19, 5, 3, 2340.0,  800.0, 2340.9,  800.7),
(20, 5, 4, 1920.0, 1400.0, 1921.1, 1401.0),

(21, 6, 1, 1920.0, 1080.0, 1922.0, 1080.0),
(22, 6, 2, 1500.0,  800.0, 1502.0,  800.0),
(23, 6, 3, 2340.0,  800.0, 2342.0,  800.0),
(24, 6, 4, 1920.0, 1400.0, 1922.0, 1400.0),

(25, 7, 1, 1920.0, 1080.0, 1920.0, 1080.0),
(26, 7, 2, 1500.0,  800.0, 1500.0,  800.0),
(27, 7, 3, 2340.0,  800.0, 2340.0,  800.0),
(28, 7, 4, 1920.0, 1400.0, 1920.0, 1400.0);

-- 7. Сеансы показа:
--    Сеанс 1: штатный показ в Зале 1 (4 инцидента, FSI = 97.99% -> завершается успешно).
--    Сеанс 2: граничный случай (0 инцидентов, FSI = 100.00% -> эталонный показ).
--    Сеанс 3: аварийный показ с критической потерей кадров (FSI < 90% -> статус aborted).
INSERT INTO show_session (id_session, scheduled_time, id_hall, id_program, id_employee, viewers_count, status, total_expected_frames) VALUES
(1, '2026-11-20 14:00:00', 1, 1, 1, 120, 'in_progress', 162000),
(2, '2026-11-21 16:00:00', 2, 2, 4,  45, 'in_progress', 108000),
(3, '2026-11-22 19:00:00', 1, 2, 1,  95, 'in_progress', 108000);

-- 8. Привязка проекционных каналов к сеансам (M:N)
INSERT INTO session_projector (id, id_session, id_profile, stream_channel, rendering_load_percent, dropped_frames) VALUES
(1, 1, 1, 1, 74.50, 0),
(2, 1, 2, 2, 76.20, 0),
(3, 1, 3, 3, 81.40, 0),
(4, 1, 4, 4, 73.10, 0),
(5, 1, 5, 5, 75.80, 0),
(6, 2, 6, 1, 68.00, 0),
(7, 2, 7, 2, 67.50, 0),
(8, 3, 1, 1, 88.00, 0),
(9, 3, 3, 3, 96.50, 0);

-- 9. Журнал инцидентов телеметрии
INSERT INTO telemetry_incident (id_incident, id_session, id_projector, incident_time, incident_type, severity, description, dropped_frames) VALUES
(1, 1, 3, '2026-11-20 14:15:20', 'thermal_warning', 'WARNING',  'Температура лазера достигла 68.5 C',          0),
(2, 1, 2, '2026-11-20 14:24:10', 'sync_jitter',     'WARNING',  'Сдвиг тактового импульса Genlock на 12 мс',   4),
(3, 1, 3, '2026-11-20 14:35:45', 'decoder_error',   'ERROR',    'Задержка буферизации кадра Dome Master 8K',  18),
(4, 1, 5, '2026-11-20 14:48:02', 'sync_jitter',     'WARNING',  'Кратковременный сетевой джиттер канала #5',   2),
(5, 3, 3, '2026-11-22 19:12:00', 'decoder_error',   'CRITICAL', 'Срыв синхронного декодирования видеопотока', 12500),
(6, 3, 1, '2026-11-22 19:18:30', 'sync_jitter',     'ERROR',    'Потеря синхросигнала медиасервера',           2500);

-- Сдвиг счётчиков автоинкремента IDENTITY после загрузки фиксированных ID
ALTER TABLE hall                   ALTER COLUMN id_hall       RESTART WITH 100;
ALTER TABLE media_program          ALTER COLUMN id_program    RESTART WITH 100;
ALTER TABLE employee               ALTER COLUMN id_employee   RESTART WITH 100;
ALTER TABLE projector              ALTER COLUMN id_projector  RESTART WITH 100;
ALTER TABLE calibration_profile    ALTER COLUMN id_profile    RESTART WITH 100;
ALTER TABLE calibration_grid_point ALTER COLUMN id_grid_point RESTART WITH 100;
ALTER TABLE show_session           ALTER COLUMN id_session    RESTART WITH 100;
ALTER TABLE session_projector      ALTER COLUMN id            RESTART WITH 100;
ALTER TABLE telemetry_incident     ALTER COLUMN id_incident   RESTART WITH 100;