package com.familyhealth.security;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * Overrides, for the current thread, who outgoing internal calls act for. Without an override the
 * {@link AccountIdResolver} decides (normally: the account of the incoming request, if any).
 */
public final class CallContext {

    /** null = no override; empty = act as the service itself; present = act for that account. */
    private static final ThreadLocal<Optional<Long>> OVERRIDE = new ThreadLocal<>();

    private CallContext() {
    }

    /** Runs {@code call} with outgoing requests acting for {@code accountId}. */
    public static <T> T asAccount(long accountId, Supplier<T> call) {
        return with(Optional.of(accountId), call);
    }

    /** Runs {@code call} with outgoing requests using a service token (e.g. login, before there is an account). */
    public static <T> T asService(Supplier<T> call) {
        return with(Optional.empty(), call);
    }

    /** The override for this thread, or null if there is none. */
    static Optional<Long> override() {
        return OVERRIDE.get();
    }

    private static <T> T with(Optional<Long> identity, Supplier<T> call) {
        Optional<Long> previous = OVERRIDE.get();
        OVERRIDE.set(identity);
        try {
            return call.get();
        } finally {
            if (previous == null) OVERRIDE.remove(); else OVERRIDE.set(previous);
        }
    }
}
