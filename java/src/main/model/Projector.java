package model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "projector")
@Getter
@Setter
@NoArgsConstructor
public class Projector {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_projector")
    private int idProjector;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "id_hall", nullable = false)
    private Hall hall;

    @Column(name = "model", nullable = false, length = 120)
    private String model;

    @Column(name = "serial_number", nullable = false, unique = true, length = 60)
    private String serialNumber;

    @Column(name = "resolution_width", nullable = false)
    private int resolutionWidth;

    @Column(name = "resolution_height", nullable = false)
    private int resolutionHeight;

    @Column(name = "max_lumens", nullable = false)
    private int maxLumens;

    @Column(name = "ip_address", nullable = false, unique = true, length = 45)
    private String ipAddress;

    @Column(name = "status", nullable = false, length = 30)
    private String status;

    @Column(name = "is_powered_on", nullable = false)
    private boolean poweredOn;

    @Column(name = "laser_temp_celsius", nullable = false)
    private double laserTempCelsius;

    @Column(name = "media_server_link", nullable = false)
    private boolean mediaServerLink;

    public static final double MAX_LASER_TEMP_CELSIUS = 70.0;

    public Projector(
            int idProjector,
            Hall hall,
            String model,
            String serialNumber,
            int resolutionWidth,
            int resolutionHeight,
            int maxLumens,
            String ipAddress,
            String status
    ) {
        this.idProjector = idProjector;
        this.hall = hall;
        this.model = model;
        this.serialNumber = serialNumber;
        this.resolutionWidth = resolutionWidth;
        this.resolutionHeight = resolutionHeight;
        this.maxLumens = maxLumens;
        this.ipAddress = ipAddress;
        this.status = status;
    }

    /**
     * Алгоритм 4: Проверка аппаратной готовности кластера проекторов к запуску сеанса.
     * Временная сложность: O(N). Ёмкостная: O(N) в худшем случае.
     *
     * @param projectors список проекторов кластера
     * @return список ID проекторов, не готовых к сеансу (пустой — кластер готов)
     */
    public static List<Integer> checkProjectorsReadiness(List<Projector> projectors) {
        if (projectors == null || projectors.isEmpty()) {
            return Collections.emptyList();
        }
        List<Integer> notReadyIds = new ArrayList<>();
        for (Projector p : projectors) {
            if (!p.isPoweredOn() || p.getLaserTempCelsius() >= MAX_LASER_TEMP_CELSIUS || !p.isMediaServerLink()) {
                notReadyIds.add(p.getIdProjector());
            }
        }
        return notReadyIds;
    }

}
