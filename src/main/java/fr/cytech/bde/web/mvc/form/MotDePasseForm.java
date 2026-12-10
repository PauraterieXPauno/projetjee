package fr.cytech.bde.web.mvc.form;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Formulaire de changement de mot de passe.
 */
public class MotDePasseForm {

    @NotBlank(message = "Le mot de passe actuel est obligatoire.")
    private String actuel;

    @NotBlank(message = "Le nouveau mot de passe est obligatoire.")
    @Size(min = 12, max = 72, message = "Le nouveau mot de passe doit contenir entre 12 et 72 caractères.")
    private String nouveau;

    @NotBlank(message = "La confirmation du nouveau mot de passe est obligatoire.")
    private String confirmation;

    public String getActuel() {
        return actuel;
    }

    public void setActuel(String actuel) {
        this.actuel = actuel;
    }

    public String getNouveau() {
        return nouveau;
    }

    public void setNouveau(String nouveau) {
        this.nouveau = nouveau;
    }

    public String getConfirmation() {
        return confirmation;
    }

    public void setConfirmation(String confirmation) {
        this.confirmation = confirmation;
    }
}
