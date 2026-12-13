package repository;

import model.TelemetryIncident;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface TelemetryIncidentRepository extends JpaRepository<TelemetryIncident, Integer> {

    List<TelemetryIncident> findBySession_IdSessionOrderByIdIncidentAsc(int sessionId);

}