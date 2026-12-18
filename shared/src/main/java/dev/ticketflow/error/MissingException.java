package dev.ticketflow.error;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class MissingException extends RuntimeException {
    public MissingException(String message) {
        super(message);
    }
}
