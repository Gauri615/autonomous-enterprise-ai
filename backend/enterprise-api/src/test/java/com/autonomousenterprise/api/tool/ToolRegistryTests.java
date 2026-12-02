package com.autonomousenterprise.api.tool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class ToolRegistryTests {

	private final ToolRegistry registry = new ToolRegistry(new ObjectMapper());
	private final ObjectMapper objectMapper = new ObjectMapper();

	@Test
	void acceptsOnlyTheRegisteredBoundedDiagnosticSchema() throws Exception {
		var input = objectMapper.readTree("""
				{"category":"network","symptom":"Intermittent connection drops"}
				""");

		var action = registry.validate(ToolRegistry.TOOL_KEY, ToolRegistry.TOOL_VERSION, input);
		var result = registry.parseResult(registry.simulate(action));

		assertThat(result.path("simulationOnly").asBoolean()).isTrue();
		assertThat(result.path("effect").asText()).isEqualTo("No enterprise system was changed.");
	}

	@Test
	void rejectsUnknownToolsCategoriesAndAdditionalInputFields() throws Exception {
		assertThatThrownBy(() -> registry.validate(
				"execute.arbitrary", ToolRegistry.TOOL_VERSION, objectMapper.readTree("""
						{"category":"network","symptom":"x"}
						""")))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> registry.validate(
				ToolRegistry.TOOL_KEY, ToolRegistry.TOOL_VERSION, objectMapper.readTree("""
						{"category":"shell","symptom":"x"}
						""")))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> registry.validate(
				ToolRegistry.TOOL_KEY, ToolRegistry.TOOL_VERSION, objectMapper.readTree("""
						{"category":"network","symptom":"x","command":"whoami"}
						""")))
				.isInstanceOf(IllegalArgumentException.class);
	}
}
