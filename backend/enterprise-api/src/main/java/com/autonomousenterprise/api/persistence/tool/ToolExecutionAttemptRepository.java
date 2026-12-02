package com.autonomousenterprise.api.persistence.tool;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ToolExecutionAttemptRepository
		extends JpaRepository<ToolExecutionAttempt, ToolExecutionAttemptId> {
}
