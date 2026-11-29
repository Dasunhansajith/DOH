package lk.doh.admin;

/**
 * Exposes the active CSRF header name and token for credentialed admin SPA requests.
 */
public record AdminCsrfResponse(String token, String headerName, String parameterName) {}

