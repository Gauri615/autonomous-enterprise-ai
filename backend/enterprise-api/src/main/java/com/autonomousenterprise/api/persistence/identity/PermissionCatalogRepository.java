package com.autonomousenterprise.api.persistence.identity;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PermissionCatalogRepository extends JpaRepository<PermissionCatalog, String> {

	Optional<PermissionCatalog> findByPermissionKeyAndStatus(String permissionKey, PermissionStatus status);
}
