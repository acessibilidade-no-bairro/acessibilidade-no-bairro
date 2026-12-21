package br.com.acessibilidadenobairro.shared.exception;

import java.time.Duration;

public class TooManyLoginAttemptsException extends RuntimeException {
    private final Duration remaining;

    public TooManyLoginAttemptsException(String message, Duration remaining) {
        super(message);
        this.remaining = remaining;
    }

    public Duration getRemaining(){
        return remaining;
    }
}
