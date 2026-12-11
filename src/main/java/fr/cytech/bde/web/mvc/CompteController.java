package fr.cytech.bde.web.mvc;

import fr.cytech.bde.domain.Utilisateur;
import fr.cytech.bde.security.UtilisateurPrincipal;
import fr.cytech.bde.service.UtilisateurService;
import fr.cytech.bde.service.exception.BusinessException;
import fr.cytech.bde.web.mvc.form.IdentiteForm;
import fr.cytech.bde.web.mvc.form.MotDePasseForm;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Gestion du compte de l'utilisateur connecté.
 */
@Controller
@RequestMapping("/compte")
public class CompteController {

    private final UtilisateurService utilisateurService;
    private final SecurityContextRepository securityContextRepository =
            new HttpSessionSecurityContextRepository();

    public CompteController(UtilisateurService utilisateurService) {
        this.utilisateurService = utilisateurService;
    }

    @GetMapping
    public String compte(@AuthenticationPrincipal UtilisateurPrincipal principal, Model model) {
        preparerPage(utilisateurService.trouver(principal.getId()), model);
        return "compte";
    }

    @PostMapping("/identite")
    public String modifierIdentite(@AuthenticationPrincipal UtilisateurPrincipal principal,
                                   @Valid @ModelAttribute("identiteForm") IdentiteForm form,
                                   BindingResult result,
                                   Model model,
                                   RedirectAttributes redirectAttributes,
                                   HttpServletRequest request,
                                   HttpServletResponse response) {
        if (result.hasErrors()) {
            preparerPage(utilisateurService.trouver(principal.getId()), model);
            return "compte";
        }
        try {
            Utilisateur utilisateur = utilisateurService.modifierIdentite(
                    principal.getId(), form.getEmail(), form.getIdentifiant());
            rafraichirAuthentification(utilisateur, request, response);
            redirectAttributes.addFlashAttribute("succes",
                    "Vos informations de connexion ont été mises à jour.");
            return "redirect:/compte";
        } catch (BusinessException exception) {
            result.reject("identite.refusee", exception.getMessage());
            preparerPage(utilisateurService.trouver(principal.getId()), model);
            return "compte";
        }
    }

    @PostMapping("/mot-de-passe")
    public String changerMotDePasse(@AuthenticationPrincipal UtilisateurPrincipal principal,
                                    @Valid @ModelAttribute("motDePasseForm") MotDePasseForm form,
                                    BindingResult result,
                                    Model model,
                                    RedirectAttributes redirectAttributes) {
        if (form.getNouveau() != null
                && !form.getNouveau().equals(form.getConfirmation())) {
            result.rejectValue("confirmation", "confirmation.differente",
                    "Les mots de passe ne correspondent pas.");
        }
        if (result.hasErrors()) {
            preparerPage(utilisateurService.trouver(principal.getId()), model);
            return "compte";
        }
        try {
            utilisateurService.changerMotDePasse(principal.getId(), form.getActuel(), form.getNouveau());
            redirectAttributes.addFlashAttribute("succes", "Votre mot de passe a été modifié.");
            return "redirect:/compte";
        } catch (BusinessException exception) {
            result.rejectValue("actuel", "motDePasse.actuel", exception.getMessage());
            preparerPage(utilisateurService.trouver(principal.getId()), model);
            return "compte";
        }
    }

    private void preparerPage(Utilisateur utilisateur, Model model) {
        model.addAttribute("utilisateur", utilisateur);
        if (!model.containsAttribute("identiteForm")) {
            model.addAttribute("identiteForm", IdentiteForm.depuis(utilisateur));
        }
        if (!model.containsAttribute("motDePasseForm")) {
            model.addAttribute("motDePasseForm", new MotDePasseForm());
        }
    }

    /**
     * Remplace le principal en session après un changement d'email ou
     * d'identifiant, afin que l'interface affiche immédiatement les
     * nouvelles valeurs sans exiger une reconnexion.
     */
    private void rafraichirAuthentification(Utilisateur utilisateur,
                                            HttpServletRequest request,
                                            HttpServletResponse response) {
        UtilisateurPrincipal principal = UtilisateurPrincipal.depuis(utilisateur);
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities());
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
    }
}
