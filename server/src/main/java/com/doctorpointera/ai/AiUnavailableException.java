package com.doctorpointera.ai;

/** The AI service is off, slow or returned garbage. Callers must fail closed: never invent an answer. */
public class AiUnavailableException extends RuntimeException {
    public enum Reason { NOT_CONFIGURED, TIMEOUT, HTTP_ERROR, BAD_RESPONSE }

    private final Reason reason;

    public AiUnavailableException(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}
