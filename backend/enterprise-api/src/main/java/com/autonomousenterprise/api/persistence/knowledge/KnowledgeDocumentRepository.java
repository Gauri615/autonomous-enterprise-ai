package com.autonomousenterprise.api.persistence.knowledge;

import com.autonomousenterprise.api.persistence.identity.GrantStatus;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembershipStatus;
import com.autonomousenterprise.api.persistence.identity.RoleStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface KnowledgeDocumentRepository extends JpaRepository<KnowledgeDocument, UUID> {

	Optional<KnowledgeDocument> findByOrganization_OrganizationIdAndDocumentId(
			UUID organizationId, UUID documentId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select document
			from KnowledgeDocument document
			where document.organization.organizationId = :organizationId
				and document.documentId = :documentId
			""")
	Optional<KnowledgeDocument> findForUpdate(
			@Param("organizationId") UUID organizationId,
			@Param("documentId") UUID documentId);

	@Query("""
			select document
			from KnowledgeDocument document
			where document.organization.organizationId = :organizationId
				and document.status = :activeStatus
				and (
					:cursorAt is null
					or document.createdAt < :cursorAt
					or (document.createdAt = :cursorAt and document.documentId < :cursorId)
				)
				and (
					document.accessMode = :organizationWide
					or exists (
						select userGrant.documentUserGrantId
						from KnowledgeDocumentUserGrant userGrant
						where userGrant.organization.organizationId = :organizationId
							and userGrant.document.documentId = document.documentId
							and userGrant.membership.membershipId = :membershipId
							and userGrant.status = :activeGrant
					)
					or exists (
						select roleGrant.documentRoleGrantId
						from KnowledgeDocumentRoleGrant roleGrant, MembershipRole membershipRole
						where roleGrant.organization.organizationId = :organizationId
							and roleGrant.document.documentId = document.documentId
							and roleGrant.status = :activeGrant
							and membershipRole.organization.organizationId = :organizationId
							and membershipRole.membership.membershipId = :membershipId
							and membershipRole.status = :activeMembershipRole
							and membershipRole.membership.status = :activeMembership
							and membershipRole.role.status = :activeRole
							and roleGrant.role.roleId = membershipRole.role.roleId
					)
				)
			order by document.createdAt desc, document.documentId desc
			""")
	List<KnowledgeDocument> findVisiblePage(
			@Param("organizationId") UUID organizationId,
			@Param("membershipId") UUID membershipId,
			@Param("activeStatus") KnowledgeDocumentStatus activeStatus,
			@Param("organizationWide") KnowledgeAccessMode organizationWide,
			@Param("activeGrant") GrantStatus activeGrant,
			@Param("activeMembershipRole") GrantStatus activeMembershipRole,
			@Param("activeRole") RoleStatus activeRole,
			@Param("activeMembership") OrganizationMembershipStatus activeMembership,
			@Param("cursorAt") java.time.Instant cursorAt,
			@Param("cursorId") UUID cursorId,
			Pageable pageable);

	@Query("""
			select document
			from KnowledgeDocument document
			where document.organization.organizationId = :organizationId
				and document.documentId = :documentId
				and document.status = :activeStatus
				and (
					document.accessMode = :organizationWide
					or exists (
						select userGrant.documentUserGrantId
						from KnowledgeDocumentUserGrant userGrant
						where userGrant.organization.organizationId = :organizationId
							and userGrant.document.documentId = document.documentId
							and userGrant.membership.membershipId = :membershipId
							and userGrant.status = :activeGrant
					)
					or exists (
						select roleGrant.documentRoleGrantId
						from KnowledgeDocumentRoleGrant roleGrant, MembershipRole membershipRole
						where roleGrant.organization.organizationId = :organizationId
							and roleGrant.document.documentId = document.documentId
							and roleGrant.status = :activeGrant
							and membershipRole.organization.organizationId = :organizationId
							and membershipRole.membership.membershipId = :membershipId
							and membershipRole.status = :activeMembershipRole
							and membershipRole.membership.status = :activeMembership
							and membershipRole.role.status = :activeRole
							and roleGrant.role.roleId = membershipRole.role.roleId
					)
				)
			""")
	Optional<KnowledgeDocument> findVisibleDocument(
			@Param("organizationId") UUID organizationId,
			@Param("documentId") UUID documentId,
			@Param("membershipId") UUID membershipId,
			@Param("activeStatus") KnowledgeDocumentStatus activeStatus,
			@Param("organizationWide") KnowledgeAccessMode organizationWide,
			@Param("activeGrant") GrantStatus activeGrant,
			@Param("activeMembershipRole") GrantStatus activeMembershipRole,
			@Param("activeRole") RoleStatus activeRole,
			@Param("activeMembership") OrganizationMembershipStatus activeMembership);

}
