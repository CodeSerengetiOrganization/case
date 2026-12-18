package com.case_api.packet;

/**
 * Packet text is null or blank. This is a CASE bug on the ranked path.
 */
public class BlankPacketException extends RuntimeException {

	public BlankPacketException(String message) {
		super(message);
	}
}
