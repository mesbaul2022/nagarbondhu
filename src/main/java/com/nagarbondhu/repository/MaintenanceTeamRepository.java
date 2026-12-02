package com.nagarbondhu.repository;

import com.nagarbondhu.entity.MaintenanceTeam;
import com.nagarbondhu.entity.enums.ComplaintCategory;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MaintenanceTeamRepository extends JpaRepository<MaintenanceTeam, Long> {
    boolean existsByTeamName(String teamName);

    boolean existsByTeamNameIgnoreCase(String teamName);

    boolean existsByTeamNameIgnoreCaseAndIdNot(String teamName, Long id);

    @EntityGraph(attributePaths = "members")
    List<MaintenanceTeam> findAllByOrderByIdAsc();

    @EntityGraph(attributePaths = "members")
    Optional<MaintenanceTeam> findWithMembersById(Long id);

    List<MaintenanceTeam> findByCategoryAndActiveTrue(ComplaintCategory category);

    List<MaintenanceTeam> findByMembersId(Long userId);
}
