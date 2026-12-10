package fr.cytech.bde.web.mvc;

import fr.cytech.bde.service.UtilisateurService;
import fr.cytech.bde.service.exception.BusinessException;
import fr.cytech.bde.web.mvc.form.InscriptionForm;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Inscription publique d'un nouveau compte.
 *
 * <p>Le compte créé ne connecte pas automatiquement l'utilisateur : il est
 * redirigé vers la page de connexion avec un message de confirmation.</p>
 */
@Controller
public class InscriptionController {

    private final UtilisateurService utilisateurService;

    public InscriptionController(UtilisateurService utilisateurService) {
        this.utilisateurService = utilisateurService;
    }

    @GetMapping("/inscription")
    public String formulaire(Model model) {
        if (!model.containsAttribute("inscriptionForm")) {
            model.addAttribute("inscriptionForm", new InscriptionForm());
        }
        return "inscription";
    }

    @PostMapping("/inscription")
    public String inscrire(@Valid @ModelAttribute("inscriptionForm") InscriptionForm form,
                           BindingResult result,
                           RedirectAttributes redirectAttributes) {
        if (form.getMotDePasse() != null
                && !form.getMotDePasse().equals(form.getConfirmation())) {
            result.rejectValue("confirmation", "confirmation.differente",
                    "Les mots de passe ne correspondent pas.");
        }
        if (result.hasErrors()) {
            return "inscription";
        }
        try {
            utilisateurService.creer(form.getEmail(), form.getIdentifiant(), form.getMotDePasse());
        } catch (BusinessException exception) {
            result.reject("inscription.refusee", exception.getMessage());
            return "inscription";
        }
        redirectAttributes.addFlashAttribute("succes",
                "Votre compte a bien été créé. Vous pouvez maintenant vous connecter.");
        return "redirect:/";
    }
}
