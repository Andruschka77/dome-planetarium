package repository;

import model.MediaProgram;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MediaProgramRepository extends JpaRepository<MediaProgram, Integer> {
}