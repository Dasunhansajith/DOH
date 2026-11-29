package lk.doh.exception;

import java.util.Collections;
import java.util.Map;

public class InvalidRegistrationInputException extends RuntimeException {

    private final Map<String, String> fieldErrors;

    public InvalidRegistrationInputException(String message, Map<String, String> fieldErrors) {
        super(message);
        this.fieldErrors = fieldErrors == null ? Collections.emptyMap() : Map.copyOf(fieldErrors);
    }

    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }
}

