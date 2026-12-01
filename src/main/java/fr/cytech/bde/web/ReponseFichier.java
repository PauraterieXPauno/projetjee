package fr.cytech.bde.web;

import fr.cytech.bde.service.dto.FichierDocument;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.nio.charset.StandardCharsets;

/**
 * Construit la réponse HTTP de téléchargement commune aux vues MVC et à l'API.
 */
public final class ReponseFichier {

    private ReponseFichier() {
    }

    public static ResponseEntity<Resource> construire(FichierDocument fichier) {
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(fichier.nomOriginal(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(mediaType(fichier.typeMime()))
                .contentLength(fichier.taille())
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(fichier.ressource());
    }

    private static MediaType mediaType(String typeMime) {
        if (typeMime == null || typeMime.isBlank()) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
        try {
            return MediaType.parseMediaType(typeMime);
        } catch (IllegalArgumentException exception) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
    }
}
