package com.llmanalytics.domain.repository;

import com.llmanalytics.domain.model.Iteration;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface IterationRepository extends JpaRepository<Iteration, UUID> {

    List<Iteration> findByExperimentIdOrderByCreatedAtDesc(UUID experimentId);

    Optional<Iteration> findByExperimentIdAndNormalisedName(UUID experimentId, String normalisedName);

    @Query("""
            SELECT i.id, p.name, e.name, i.name
            FROM Iteration i
            JOIN Experiment e ON i.experimentId = e.id
            JOIN Project p ON e.projectId = p.id
            ORDER BY p.name ASC, e.name ASC, i.name ASC
            """)
    List<Object[]> findAllCatalogRows();
}
