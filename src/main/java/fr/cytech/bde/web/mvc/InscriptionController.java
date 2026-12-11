package fr.cytech.bde.web.mvc;

import fr.cytech.bde.domain.Utilisateur;
import fr.cytech.bde.security.AdministrateurService;
import fr.cytech.bde.service.UtilisateurService;
import fr.cytech.bde.service.exception.BusinessException;
import fr.cytech.bde.web.mvc.form.InscriptionForm;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Création d'un compte par l'administrateur.
 *
 * <p>L'administrateur saisit l'e-mail, l'identifiant et un mot de passe
 * temporaire. Il communique ensuite ces informations au nouveau membre, qui
 * peut les modifier depuis son espace compte après sa première connexion.</p>
 */
@Controller
public class InscriptionController {

    private final UtilisateurService utilisateurService;
    private final AdministrateurService administrateurService;

    public InscriptionController(UtilisateurService utilisateurService,
                                 AdministrateurService administrateurService) {
        this.utilisateurService = utilisateurService;
        this.administrateurService = administrateurService;
    }

    @GetMapping("/inscription")
    public String formulaire(Model model) {
        verifierAdministrateur();
        if (!model.containsAttribute("inscriptionForm")) {
            model.addAttribute("inscriptionForm", new InscriptionForm());
        }
        return "inscription";
    }

    @PostMapping("/inscription")
    public String inscrire(@Valid @ModelAttribute("inscriptionForm") InscriptionForm form,
                           BindingResult result,
                           RedirectAttributes redirectAttributes) {
        verifierAdministrateur();
        if (form.getMotDePasse() != null
                && !form.getMotDePasse().equals(form.getConfirmation())) {
            result.rejectValue("confirmation", "confirmation.differente",
                    "Les mots de passe ne correspondent pas.");
        }
        if (result.hasErrors()) {
            return "inscription";
        }
        try {
            Utilisateur utilisateur = utilisateurService.creer(
                    form.getEmail(), form.getIdentifiant(), form.getMotDePasse());
            redirectAttributes.addFlashAttribute("succes",
                    "Le compte « " + utilisateur.getIdentifiant() + " » a été créé. "
                            + "Communiquez son mot de passe temporaire au membre : "
                            + "il pourra le modifier depuis « Mon compte ».");
        } catch (BusinessException exception) {
            result.reject("inscription.refusee", exception.getMessage());
            return "inscription";
        }
        return "redirect:/inscription";
    }

    private void verifierAdministrateur() {
        if (!administrateurService.estAdministrateurCourant()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Seul un administrateur peut créer un compte.");
        }
    }
}
