package repository;

import model.CalibrationProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CalibrationProfileRepository extends JpaRepository<CalibrationProfile, Integer> {
    List<CalibrationProfile> findByProjector_Hall_IdHallAndActiveTrueOrderByProjector_IdProjectorAsc(int hallId);
}
