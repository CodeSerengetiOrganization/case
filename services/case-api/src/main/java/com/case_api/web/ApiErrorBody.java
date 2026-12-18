package com.case_api.web;

/**
 * Fixed error body for product APIs. Do not copy exception text into {@code message}.
 */
public record ApiErrorBody(String message) {
}
