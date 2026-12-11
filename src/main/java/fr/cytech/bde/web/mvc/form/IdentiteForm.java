package fr.cytech.bde.web.mvc.form;

import fr.cytech.bde.domain.Utilisateur;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Formulaire de modification des informations de connexion.
 */
public class IdentiteForm {

    @NotBlank(message = "L'adresse e-mail est obligatoire.")
    @Email(message = "L'adresse e-mail est invalide.")
    @Size(max = 160, message = "L'adresse e-mail est trop longue.")
    private String email;

    @NotBlank(message = "L'identifiant est obligatoire.")
    @Pattern(regexp = "[a-zA-Z0-9._-]{3,60}",
            message = "L'identifiant doit contenir de 3 à 60 caractères : lettres, chiffres, point, tiret ou underscore.")
    private String identifiant;

    public static IdentiteForm depuis(Utilisateur utilisateur) {
        IdentiteForm form = new IdentiteForm();
        form.setEmail(utilisateur.getEmail());
        form.setIdentifiant(utilisateur.getIdentifiant());
        return form;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getIdentifiant() {
        return identifiant;
    }

    public void setIdentifiant(String identifiant) {
        this.identifiant = identifiant;
    }
}
