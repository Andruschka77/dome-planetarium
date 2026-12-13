package repository;

import model.SessionProjector;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SessionProjectorRepository extends JpaRepository<SessionProjector, Integer> {

    List<SessionProjector> findBySession_IdSessionOrderByStreamChannelAsc(int sessionId);

}