package com.case_api.lab.llm;

import com.case_api.llm.GeminiApiKeyMissingException;
import com.case_api.llm.LlmClient;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * LAB: file packet → {@link LlmClient}. Not a plant path. Enable with profile {@code lab}.
 */
@RestController
@RequestMapping("/lab/llm")
@Profile("lab")
public class LabLlmController {

	private final LabPacketClasspathReader packetReader;
	private final LlmClient llmClient;

	public LabLlmController(LabPacketClasspathReader packetReader, LlmClient llmClient) {
		this.packetReader = packetReader;
		this.llmClient = llmClient;
	}

	@PostMapping("/rank-from-file")
	public ResponseEntity<LabRankFromFileResponse> rankFromFile(
			@RequestParam(name = "packet", defaultValue = LabPacketClasspathReader.DEFAULT_PACKET)
					String packetPath) {
		try {
			String packet = packetReader.read(packetPath);
			String modelText = llmClient.generate(packet);
			return ResponseEntity.ok(new LabRankFromFileResponse(packetPath, modelText));
		}
		catch (IllegalArgumentException ex) {
			String message = ex.getMessage() == null ? "bad request" : ex.getMessage();
			HttpStatus status = message.contains("not found") ? HttpStatus.NOT_FOUND : HttpStatus.BAD_REQUEST;
			throw new ResponseStatusException(status, message, ex);
		}
		catch (GeminiApiKeyMissingException ex) {
			throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage(), ex);
		}
		catch (Exception ex) {
			String message = ex.getMessage() == null ? "generate failed" : ex.getMessage();
			throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, message, ex);
		}
	}
}
