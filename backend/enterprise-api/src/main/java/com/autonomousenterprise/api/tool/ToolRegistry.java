package com.autonomousenterprise.api.tool;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class ToolRegistry {

	public static final String TOOL_KEY = "simulate.support-diagnostic";
	public static final String TOOL_VERSION = "1";
	private static final Set<String> CATEGORIES = Set.of("network", "account", "device", "access");

	private final ObjectMapper objectMapper;

	public ToolRegistry(ObjectMapper objectMapper) {
		this.objectMapper = objectMapper;
	}

	public ValidatedAction validate(String toolKey, String version, JsonNode arguments) {
		if (!TOOL_KEY.equals(toolKey) || !TOOL_VERSION.equals(version)
				|| arguments == null || !arguments.isObject()
				|| arguments.size() != 2
				|| !arguments.has("category") || !arguments.has("symptom")) {
			throw new IllegalArgumentException("The requested simulated tool input is invalid.");
		}
		JsonNode categoryNode = arguments.get("category");
		JsonNode symptomNode = arguments.get("symptom");
		if (categoryNode == null || !categoryNode.isTextual()
				|| !CATEGORIES.contains(categoryNode.textValue())
				|| symptomNode == null || !symptomNode.isTextual()
				|| symptomNode.textValue().isBlank()
				|| symptomNode.textValue().codePointCount(0, symptomNode.textValue().length()) > 240) {
			throw new IllegalArgumentException("The requested simulated tool input is invalid.");
		}
		ObjectNode canonical = objectMapper.createObjectNode();
		canonical.put("category", categoryNode.textValue());
		canonical.put("symptom", symptomNode.textValue());
		try {
			return new ValidatedAction(categoryNode.textValue(), objectMapper.writeValueAsString(canonical));
		}
		catch (JsonProcessingException exception) {
			throw new IllegalStateException("The simulated tool input could not be serialized.", exception);
		}
	}

	public ValidatedAction validateStored(String toolKey, String version, String canonicalArguments) {
		try {
			return validate(toolKey, version, objectMapper.readTree(canonicalArguments));
		}
		catch (JsonProcessingException exception) {
			throw new IllegalStateException("The stored simulated tool proposal is invalid.", exception);
		}
	}

	public String simulate(ValidatedAction action) {
		String summary = switch (action.category()) {
			case "network" -> "Simulation suggests checking the approved network troubleshooting guide.";
			case "account" -> "Simulation suggests following the approved account-support procedure.";
			case "device" -> "Simulation suggests collecting device details for human support.";
			case "access" -> "Simulation suggests asking an authorized administrator to review access.";
			default -> throw new IllegalStateException("The stored tool category is not supported.");
		};
		return "{\"simulationOnly\":true,\"toolKey\":\"" + TOOL_KEY
				+ "\",\"category\":\"" + action.category()
				+ "\",\"summary\":\"" + summary
				+ "\",\"effect\":\"No enterprise system was changed.\"}";
	}

	public JsonNode parseResult(String json) {
		try {
			return objectMapper.readTree(json);
		}
		catch (JsonProcessingException exception) {
			throw new IllegalStateException("The simulated result could not be read.", exception);
		}
	}

	public record ValidatedAction(String category, String canonicalArguments) {
	}
}
