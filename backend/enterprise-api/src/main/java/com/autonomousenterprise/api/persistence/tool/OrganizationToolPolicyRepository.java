package com.autonomousenterprise.api.persistence.tool;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrganizationToolPolicyRepository
		extends JpaRepository<OrganizationToolPolicy, OrganizationToolPolicyId> {

	Optional<OrganizationToolPolicy> findTopById_OrganizationIdAndId_ToolDefinitionIdOrderById_PolicyVersionDesc(
			UUID organizationId, UUID toolDefinitionId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select policy
			from OrganizationToolPolicy policy, ToolDefinition definition
			where policy.id.organizationId = :organizationId
				and policy.id.toolDefinitionId = definition.toolDefinitionId
				and definition.toolKey = :toolKey
				and definition.version = :toolVersion
				and definition.status = :definitionStatus
			order by policy.id.policyVersion desc
			""")
	List<OrganizationToolPolicy> findForUpdate(
			@Param("organizationId") UUID organizationId,
			@Param("toolKey") String toolKey,
			@Param("toolVersion") String toolVersion,
			@Param("definitionStatus") ToolDefinitionStatus definitionStatus);

	@Query("""
			select policy
			from OrganizationToolPolicy policy, ToolDefinition definition
			where policy.id.organizationId = :organizationId
				and policy.id.toolDefinitionId = definition.toolDefinitionId
				and policy.id.policyVersion = (
					select max(current.id.policyVersion)
					from OrganizationToolPolicy current
					where current.id.organizationId = policy.id.organizationId
						and current.id.toolDefinitionId = policy.id.toolDefinitionId
				)
				and policy.enabled = true
				and policy.approvalRequired = true
				and definition.status = :definitionStatus
				and definition.simulatedOnly = true
			order by definition.toolKey, definition.version
			""")
	List<OrganizationToolPolicy> findLatestEnabledSimulations(
			@Param("organizationId") UUID organizationId,
			@Param("definitionStatus") ToolDefinitionStatus definitionStatus);
}
