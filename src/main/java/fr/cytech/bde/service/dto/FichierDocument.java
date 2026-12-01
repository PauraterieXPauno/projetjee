package fr.cytech.bde.service.dto;

import org.springframework.core.io.Resource;

public record FichierDocument(
        Resource ressource,
        String nomOriginal,
        String typeMime,
        long taille
) {
}
