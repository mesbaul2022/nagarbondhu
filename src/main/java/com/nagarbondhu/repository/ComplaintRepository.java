package com.nagarbondhu.repository;

import com.nagarbondhu.entity.Complaint;
import com.nagarbondhu.entity.enums.ComplaintStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ComplaintRepository extends JpaRepository<Complaint, Long>, JpaSpecificationExecutor<Complaint> {
    Optional<Complaint> findByTrackingNo(String trackingNo);

    List<Complaint> findByReporterIdOrderByCreatedAtDesc(Long reporterId);

    List<Complaint> findByAssignedTeamIdInOrderByCreatedAtDesc(Collection<Long> teamIds);

    @EntityGraph(attributePaths = "assignedTeam")
    List<Complaint> findAllByOrderByCreatedAtDesc();

    long countByStatus(ComplaintStatus status);

    boolean existsByAssignedTeamId(Long teamId);

    @Query("SELECT c.trackingNo FROM Complaint c")
    List<String> findAllTrackingNumbers();
}
