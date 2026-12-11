package fr.cytech.bde.web.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record InvitationRequest(
        @NotBlank(message = "L'e-mail ou l'identifiant du compte est obligatoire.")
        @Size(max = 160, message = "L'e-mail ou l'identifiant ne peut pas dépasser 160 caractères.")
        String compte
) {
}
