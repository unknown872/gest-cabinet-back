package gest_cabinet_back.exception;

import org.springframework.http.HttpStatus;

public class EmailServiceUnavailableException extends ApiException {

    public EmailServiceUnavailableException() {
        super(HttpStatus.SERVICE_UNAVAILABLE,
                "Le service d’e-mail n’est pas configuré. Contactez l’administrateur.");
    }
}
