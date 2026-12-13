package model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Entity
@Table(name = "media_program")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class MediaProgram {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_program")
    private int idProgram;

    @Column(name = "title", nullable = false, unique = true, length = 150)
    private String title;

    @Column(name = "duration_sec", nullable = false)
    private int durationSec;

    @Column(name = "dome_format", nullable = false, length = 50)
    private String domeFormat;

    @Column(name = "target_fps", nullable = false)
    private int targetFps;

    @Column(name = "file_checksum", length = 64)
    private String fileChecksum;

    @Column(name = "dome_master_file", length = 255)
    private String domeMasterFile;

    @Column(name = "audio_file", length = 255)
    private String audioFile;

    @Column(name = "scenario_file", length = 255)
    private String scenarioFile;

    public int getTotalExpectedFrames() {
        return durationSec * targetFps;
    }

    /**
     * Алгоритм 3: Валидация целостности медиапакета программы и корректности формата видеоряда.
     * Временная сложность: O(F). Ёмкостная: O(E).
     * @return список обнаруженных ошибок (пустой список = медиапакет валиден)
     */
    public List<String> validateMediaPackage() {
        List<String> errors = new ArrayList<>();
        if (domeMasterFile == null || domeMasterFile.isBlank()) {
            errors.add("Отсутствует обязательный компонент: dome_master_file");
        } else {
            String normalized = domeMasterFile.trim().toLowerCase(Locale.ROOT);
            if (!normalized.endsWith(".mp4") && !normalized.endsWith(".mov")) {
                errors.add("Неподдерживаемый формат файла: " + domeMasterFile);
            }
        }
        if (audioFile == null || audioFile.isBlank()) {
            errors.add("Отсутствует обязательный компонент: audio_file");
        }
        if (scenarioFile == null || scenarioFile.isBlank()) {
            errors.add("Отсутствует обязательный компонент: scenario_file");
        }
        if (fileChecksum == null || fileChecksum.isBlank()) {
            errors.add("Отсутствует обязательный компонент: checksum");
        }
        return errors;
    }

}
