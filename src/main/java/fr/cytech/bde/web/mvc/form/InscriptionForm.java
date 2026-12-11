package fr.cytech.bde.web.mvc.form;

import fr.cytech.bde.web.validation.TailleOctets;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Formulaire d'inscription à l'application.
 */
public class InscriptionForm {

    @NotBlank(message = "L'adresse e-mail est obligatoire.")
    @Email(message = "L'adresse e-mail est invalide.")
    @Size(max = 160, message = "L'adresse e-mail est trop longue.")
    private String email;

    @NotBlank(message = "L'identifiant est obligatoire.")
    @Pattern(regexp = "[a-zA-Z0-9._-]{3,60}",
            message = "L'identifiant doit contenir de 3 à 60 caractères : lettres, chiffres, point, tiret ou underscore.")
    private String identifiant;

    @NotBlank(message = "Le mot de passe est obligatoire.")
    @Size(min = 12, message = "Le mot de passe doit contenir au moins 12 caractères.")
    @TailleOctets(max = 72,
            message = "Le mot de passe ne peut pas dépasser 72 octets (les caractères accentués comptent pour plusieurs octets).")
    private String motDePasse;

    @NotBlank(message = "La confirmation du mot de passe est obligatoire.")
    private String confirmation;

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

    public String getMotDePasse() {
        return motDePasse;
    }

    public void setMotDePasse(String motDePasse) {
        this.motDePasse = motDePasse;
    }

    public String getConfirmation() {
        return confirmation;
    }

    public void setConfirmation(String confirmation) {
        this.confirmation = confirmation;
    }
}
