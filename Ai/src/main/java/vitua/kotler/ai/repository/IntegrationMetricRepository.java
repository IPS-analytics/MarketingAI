package vitua.kotler.ai.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vitua.kotler.ai.entitys.IntegrationMetricEntity;

import java.util.List;

public interface IntegrationMetricRepository extends JpaRepository<IntegrationMetricEntity, Long> {

    List<IntegrationMetricEntity> findTop20ByIdUserAndSourceOrderByFetchedAtDesc(Long idUser, String source);

    List<IntegrationMetricEntity> findTop50ByIdUserOrderByFetchedAtDesc(Long idUser);

    @Query("""
            select m from IntegrationMetricEntity m
            where m.idUser = :userId
              and (:campaignId is null or m.campaignId = :campaignId)
              and (:source is null or m.source = :source)
            order by m.fetchedAt desc
            """)
    List<IntegrationMetricEntity> searchMetrics(
            @Param("userId") Long userId,
            @Param("source") String source,
            @Param("campaignId") String campaignId);
}
