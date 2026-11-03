package dev.hkb.limitforge.exceptionHandler;

public class RateLimitStorageException extends RuntimeException{
    public RateLimitStorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
