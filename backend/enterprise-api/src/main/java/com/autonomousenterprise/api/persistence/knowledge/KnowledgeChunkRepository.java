package com.autonomousenterprise.api.persistence.knowledge;

import com.autonomousenterprise.api.persistence.identity.GrantStatus;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembershipStatus;
import com.autonomousenterprise.api.persistence.identity.RoleStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface KnowledgeChunkRepository extends JpaRepository<KnowledgeChunk, UUID> {

	List<KnowledgeChunk> findAllByOrganization_OrganizationIdAndDocument_DocumentIdOrderByChunkNumberAsc(
			UUID organizationId, UUID documentId);

	List<KnowledgeChunk> findAllByOrganization_OrganizationIdAndChunkIdIn(
			UUID organizationId, List<UUID> chunkIds);

	@Query("""
			select chunk
			from KnowledgeChunk chunk
			where chunk.organization.organizationId = :organizationId
				and chunk.document.documentId = :documentId
				and chunk.document.status = :activeStatus
				and (
					chunk.document.accessMode = :organizationWide
					or exists (
						select userGrant.documentUserGrantId
						from KnowledgeDocumentUserGrant userGrant
						where userGrant.organization.organizationId = :organizationId
							and userGrant.document.documentId = chunk.document.documentId
							and userGrant.membership.membershipId = :membershipId
							and userGrant.status = :activeGrant
					)
					or exists (
						select roleGrant.documentRoleGrantId
						from KnowledgeDocumentRoleGrant roleGrant, MembershipRole membershipRole
						where roleGrant.organization.organizationId = :organizationId
							and roleGrant.document.documentId = chunk.document.documentId
							and roleGrant.status = :activeGrant
							and membershipRole.organization.organizationId = :organizationId
							and membershipRole.membership.membershipId = :membershipId
							and membershipRole.status = :activeMembershipRole
							and membershipRole.membership.status = :activeMembership
							and membershipRole.role.status = :activeRole
							and roleGrant.role.roleId = membershipRole.role.roleId
					)
				)
			order by chunk.chunkNumber asc
			""")
	List<KnowledgeChunk> findVisibleChunks(
			@Param("organizationId") UUID organizationId,
			@Param("documentId") UUID documentId,
			@Param("membershipId") UUID membershipId,
			@Param("activeStatus") KnowledgeDocumentStatus activeStatus,
			@Param("organizationWide") KnowledgeAccessMode organizationWide,
			@Param("activeGrant") GrantStatus activeGrant,
			@Param("activeMembershipRole") GrantStatus activeMembershipRole,
			@Param("activeRole") RoleStatus activeRole,
			@Param("activeMembership") OrganizationMembershipStatus activeMembership);

	@Query("""
			select chunk
			from KnowledgeChunk chunk
			where chunk.organization.organizationId = :organizationId
				and chunk.document.status = :activeStatus
				and (
					chunk.document.accessMode = :organizationWide
					or exists (
						select userGrant.documentUserGrantId
						from KnowledgeDocumentUserGrant userGrant
						where userGrant.organization.organizationId = :organizationId
							and userGrant.document.documentId = chunk.document.documentId
							and userGrant.membership.membershipId = :membershipId
							and userGrant.status = :activeGrant
					)
					or exists (
						select roleGrant.documentRoleGrantId
						from KnowledgeDocumentRoleGrant roleGrant, MembershipRole membershipRole
						where roleGrant.organization.organizationId = :organizationId
							and roleGrant.document.documentId = chunk.document.documentId
							and roleGrant.status = :activeGrant
							and membershipRole.organization.organizationId = :organizationId
							and membershipRole.membership.membershipId = :membershipId
							and membershipRole.status = :activeMembershipRole
							and membershipRole.membership.status = :activeMembership
							and membershipRole.role.status = :activeRole
							and roleGrant.role.roleId = membershipRole.role.roleId
					)
				)
				and (
					locate(lower(:searchText), lower(chunk.content)) > 0
					or locate(lower(:searchText), lower(chunk.document.title)) > 0
				)
			order by
				case when locate(lower(:searchText), lower(chunk.document.title)) > 0 then 0 else 1 end,
				locate(lower(:searchText), lower(chunk.content)),
				chunk.document.documentId,
				chunk.chunkNumber
			""")
	List<KnowledgeChunk> searchVisibleChunks(
			@Param("organizationId") UUID organizationId,
			@Param("membershipId") UUID membershipId,
			@Param("activeStatus") KnowledgeDocumentStatus activeStatus,
			@Param("organizationWide") KnowledgeAccessMode organizationWide,
			@Param("activeGrant") GrantStatus activeGrant,
			@Param("activeMembershipRole") GrantStatus activeMembershipRole,
			@Param("activeRole") RoleStatus activeRole,
			@Param("activeMembership") OrganizationMembershipStatus activeMembership,
			@Param("searchText") String searchText,
			Pageable pageable);
}
