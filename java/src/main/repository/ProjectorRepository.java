package repository;

import model.Projector;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ProjectorRepository extends JpaRepository<Projector, Integer> {

    List<Projector> findByHall_IdHallOrderByIdProjectorAsc(int hallId);

}