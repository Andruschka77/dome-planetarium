package repository;

import model.ShowSession;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShowSessionRepository extends JpaRepository<ShowSession, Integer> {
}