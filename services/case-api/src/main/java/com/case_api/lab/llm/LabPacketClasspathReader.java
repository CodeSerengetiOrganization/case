package com.case_api.lab.llm;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * LAB: load a packet text file from working-dir lab/ when present, else classpath.
 */
@Component
public class LabPacketClasspathReader {

	public static final String DEFAULT_PACKET = "lab/4a-icing-20261124-packet.txt";

	public String read(String location) {
		String path = normalizeLabPath(location);
		Path working = Path.of(path);
		if (Files.isRegularFile(working)) {
			try {
				return Files.readString(working, StandardCharsets.UTF_8);
			}
			catch (IOException ex) {
				throw new IllegalStateException("Failed to read packet file: " + path, ex);
			}
		}
		ClassPathResource resource = new ClassPathResource(path);
		if (!resource.exists()) {
			throw new IllegalArgumentException("Classpath packet not found: " + path);
		}
		try (InputStream in = resource.getInputStream()) {
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
		catch (IOException ex) {
			throw new IllegalStateException("Failed to read classpath packet: " + path, ex);
		}
	}

	static String normalizeLabPath(String location) {
		if (location == null || location.isBlank()) {
			throw new IllegalArgumentException("packet path must not be blank");
		}
		String path = Path.of(location.trim()).normalize().toString().replace('\\', '/');
		if (!path.startsWith("lab/") || !path.endsWith(".txt") || path.contains("..")) {
			throw new IllegalArgumentException("packet path must stay under lab/ and end with .txt: " + location);
		}
		return path;
	}
}
