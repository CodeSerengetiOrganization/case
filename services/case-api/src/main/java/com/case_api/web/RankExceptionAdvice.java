package com.case_api.web;

import com.case_api.llm.GeminiApiKeyMissingException;
import com.case_api.llm.LlmClientException;
import com.case_api.llm.ModelMaxTokensException;
import com.case_api.llm.ModelTimeoutException;
import com.case_api.packet.BlankPacketException;
import com.case_api.packet.HumidityWorkCenterMissingException;
import com.case_api.packet.SpikeNotFoundException;
import com.case_api.packet.SpikeNotOpenException;
import com.case_api.packet.SpikeProductCodeBlankException;
import com.case_api.packet.SpikeWorkingOrdersEmptyException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Maps rank-package failures to fixed HTTP statuses and fixed {@code message} values.
 */
@RestControllerAdvice(basePackages = "com.case_api.rank")
public class RankExceptionAdvice {

	private static final Logger log = LoggerFactory.getLogger(RankExceptionAdvice.class);

	@ExceptionHandler(SpikeNotFoundException.class)
	public ResponseEntity<ApiErrorBody> spikeNotFound(SpikeNotFoundException ex) {
		log.warn("Rank refused: {}", ex.getMessage());
		return ResponseEntity.status(HttpStatus.NOT_FOUND)
				.body(new ApiErrorBody("The spike does not exist."));
	}

	@ExceptionHandler(SpikeNotOpenException.class)
	public ResponseEntity<ApiErrorBody> spikeNotOpen(SpikeNotOpenException ex) {
		log.warn("Rank refused: {}", ex.getMessage());
		return ResponseEntity.status(HttpStatus.CONFLICT)
				.body(new ApiErrorBody("The spike is not open."));
	}

	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	public ResponseEntity<ApiErrorBody> badSpikeId(MethodArgumentTypeMismatchException ex) {
		log.warn("Rank refused: bad spike id", ex);
		return ResponseEntity.status(HttpStatus.BAD_REQUEST)
				.body(new ApiErrorBody("The spike id is not valid."));
	}

	@ExceptionHandler(SpikeProductCodeBlankException.class)
	public ResponseEntity<ApiErrorBody> blankProductCode(SpikeProductCodeBlankException ex) {
		log.warn("Rank refused: {}", ex.getMessage());
		return ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT)
				.body(new ApiErrorBody("The spike product code is blank."));
	}

	@ExceptionHandler(SpikeWorkingOrdersEmptyException.class)
	public ResponseEntity<ApiErrorBody> emptyWorkingOrders(SpikeWorkingOrdersEmptyException ex) {
		log.warn("Rank refused: {}", ex.getMessage());
		return ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT)
				.body(new ApiErrorBody("The spike working orders are empty."));
	}

	@ExceptionHandler(HumidityWorkCenterMissingException.class)
	public ResponseEntity<ApiErrorBody> humidityWorkCenterMissing(HumidityWorkCenterMissingException ex) {
		log.warn("Rank refused: {}", ex.getMessage());
		return ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT)
				.body(new ApiErrorBody("The humidity sensor has no work center id."));
	}

	@ExceptionHandler(GeminiApiKeyMissingException.class)
	public ResponseEntity<ApiErrorBody> missingApiKey(GeminiApiKeyMissingException ex) {
		log.error("Rank refused: model API key missing", ex);
		return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
				.body(new ApiErrorBody("The model API key is not configured."));
	}

	@ExceptionHandler(ModelTimeoutException.class)
	public ResponseEntity<ApiErrorBody> modelTimeout(ModelTimeoutException ex) {
		log.error("Rank refused: model timeout", ex);
		return ResponseEntity.status(HttpStatus.GATEWAY_TIMEOUT)
				.body(new ApiErrorBody("The model did not reply in time."));
	}

	@ExceptionHandler(ModelMaxTokensException.class)
	public ResponseEntity<ApiErrorBody> maxTokens(ModelMaxTokensException ex) {
		log.error("Rank refused: model MAX_TOKENS", ex);
		return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
				.body(new ApiErrorBody("The model reply stopped at the output token limit."));
	}

	@ExceptionHandler(LlmClientException.class)
	public ResponseEntity<ApiErrorBody> llmFailure(LlmClientException ex) {
		log.error("Rank refused: model call failed", ex);
		return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
				.body(new ApiErrorBody("CASE could not get a model reply."));
	}

	@ExceptionHandler(BlankPacketException.class)
	public ResponseEntity<ApiErrorBody> blankPacket(BlankPacketException ex) {
		log.error("Rank refused: blank packet", ex);
		return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
				.body(new ApiErrorBody("The packet is blank."));
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<ApiErrorBody> unexpected(Exception ex) {
		log.error("Rank refused: unexpected failure", ex);
		return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
				.body(new ApiErrorBody("CASE could not complete the request."));
	}
}
