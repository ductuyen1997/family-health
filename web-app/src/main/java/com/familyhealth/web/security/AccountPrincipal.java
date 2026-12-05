package com.familyhealth.web.security;

import java.io.Serializable;

/** The logged-in user, stored in the HTTP session. {@code id} is the user-service account id. */
public record AccountPrincipal(long id, String email, String fullName) implements Serializable {
}
