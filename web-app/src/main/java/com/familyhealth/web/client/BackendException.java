package com.familyhealth.web.client;

import org.springframework.http.HttpStatusCode;

/** A backend service rejected the request; {@link #getMessage()} is safe to show to the user. */
public class BackendException extends RuntimeException {
    private final HttpStatusCode status;

    public BackendException(HttpStatusCode status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatusCode getStatus() {
        return status;
    }
}
