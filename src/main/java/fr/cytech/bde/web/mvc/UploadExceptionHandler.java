package fr.cytech.bde.web.mvc;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.ModelAndView;

import java.util.Map;

/**
 * Gère les dépassements de taille détectés par le conteneur avant l'entrée
 * dans le contrôleur. L'advice est volontairement global : sans handler MVC
 * associé, un advice restreint à un package ne serait pas sollicité.
 */
@ControllerAdvice
public class UploadExceptionHandler {

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    @ResponseStatus(HttpStatus.PAYLOAD_TOO_LARGE)
    public ModelAndView fichierTropVolumineux(MaxUploadSizeExceededException exception) {
        return new ModelAndView("error/business", Map.of(
                "message", "Le fichier est trop volumineux. La taille maximale autorisée est de 10 Mo."));
    }
}
