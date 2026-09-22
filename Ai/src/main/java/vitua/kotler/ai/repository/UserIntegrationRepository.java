package vitua.kotler.ai.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vitua.kotler.ai.entitys.UserIntegrationEntity;

import java.util.List;
import java.util.Optional;

public interface UserIntegrationRepository extends JpaRepository<UserIntegrationEntity, Long> {
    List<UserIntegrationEntity> findByIdUserOrderByUpdatedAtDesc(Long idUser);
    Optional<UserIntegrationEntity> findByIdUserAndSource(Long idUser, String source);
}
