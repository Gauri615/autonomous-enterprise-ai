package com.autonomousenterprise.api.persistence.identity;

import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrganizationRepository extends JpaRepository<Organization, UUID> {

	Optional<Organization> findByOrganizationKeyBytes(byte[] organizationKeyBytes);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select organization from Organization organization where organization.organizationId = :organizationId")
	Optional<Organization> findForUpdate(@Param("organizationId") UUID organizationId);

	default Optional<Organization> findByOrganizationKey(OrganizationKey organizationKey) {
		return findByOrganizationKeyBytes(organizationKey.toBytes());
	}
}
