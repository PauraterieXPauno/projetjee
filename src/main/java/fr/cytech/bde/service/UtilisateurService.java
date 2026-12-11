package fr.cytech.bde.service;

import fr.cytech.bde.domain.Utilisateur;
import fr.cytech.bde.repository.UtilisateurRepository;
import fr.cytech.bde.service.exception.BusinessException;
import fr.cytech.bde.service.exception.ResourceNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class UtilisateurService {

    public static final int LONGUEUR_MIN_MOT_DE_PASSE = 12;

    /** Au-delà de 72 octets, BCrypt refuse ou tronque silencieusement le mot de passe. */
    public static final int LONGUEUR_MAX_MOT_DE_PASSE = 72;

    private static final int LONGUEUR_MAX_EMAIL = 160;
    private static final int LONGUEUR_MAX_IDENTIFIANT = 60;

    private final UtilisateurRepository utilisateurRepository;
    private final PasswordEncoder passwordEncoder;

    public UtilisateurService(UtilisateurRepository utilisateurRepository,
                              PasswordEncoder passwordEncoder) {
        this.utilisateurRepository = utilisateurRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Recherche le compte correspondant à une adresse e-mail ou à un
     * identifiant. La recherche est insensible à la casse.
     */
    public Optional<Utilisateur> trouverParLogin(String login) {
        if (login == null || login.isBlank()) {
            return Optional.empty();
        }
        String valeur = login.trim();
        return utilisateurRepository.findByEmailIgnoreCase(valeur)
                .or(() -> utilisateurRepository.findByIdentifiantIgnoreCase(valeur));
    }

    public Utilisateur trouver(Long id) {
        return utilisateurRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.pour("Utilisateur", id));
    }

    /**
     * Modifie l'adresse e-mail et l'identifiant du compte en vérifiant
     * qu'aucun autre utilisateur ne les utilise déjà.
     */
    @Transactional
    public Utilisateur modifierIdentite(Long id, String email, String identifiant) {
        Utilisateur utilisateur = trouver(id);
        String emailNormalise = normaliser(email);
        String identifiantNormalise = normaliser(identifiant);

        verifierChamps(emailNormalise, identifiantNormalise);
        verifierDisponibilitePourModification(emailNormalise, identifiantNormalise, id);

        utilisateur.setEmail(emailNormalise);
        utilisateur.setIdentifiant(identifiantNormalise);
        return utilisateurRepository.save(utilisateur);
    }

    /**
     * Change le mot de passe après vérification du mot de passe actuel.
     */
    @Transactional
    public void changerMotDePasse(Long id, String motDePasseActuel, String nouveauMotDePasse) {
        Utilisateur utilisateur = trouver(id);
        if (motDePasseActuel == null
                || !passwordEncoder.matches(motDePasseActuel, utilisateur.getMotDePasseHash())) {
            throw new BusinessException("Le mot de passe actuel est incorrect.");
        }
        verifierMotDePasse(nouveauMotDePasse);
        utilisateur.setMotDePasseHash(passwordEncoder.encode(nouveauMotDePasse));
        utilisateurRepository.save(utilisateur);
    }

    @Transactional
    public Utilisateur creer(String email, String identifiant, String motDePasse) {
        String emailNormalise = normaliser(email);
        String identifiantNormalise = normaliser(identifiant);

        verifierChamps(emailNormalise, identifiantNormalise);
        verifierMotDePasse(motDePasse);
        verifierDisponibilite(emailNormalise, identifiantNormalise);

        Utilisateur utilisateur = new Utilisateur(
                emailNormalise,
                identifiantNormalise,
                passwordEncoder.encode(motDePasse),
                LocalDateTime.now()
        );
        return utilisateurRepository.save(utilisateur);
    }

    private void verifierChamps(String email, String identifiant) {
        if (email == null || email.isBlank()) {
            throw new BusinessException("L'adresse e-mail est obligatoire.");
        }
        if (identifiant == null || identifiant.isBlank()) {
            throw new BusinessException("L'identifiant est obligatoire.");
        }
        if (email.length() > LONGUEUR_MAX_EMAIL) {
            throw new BusinessException("L'adresse e-mail est trop longue (160 caractères maximum).");
        }
        if (identifiant.length() > LONGUEUR_MAX_IDENTIFIANT) {
            throw new BusinessException("L'identifiant est trop long (60 caractères maximum).");
        }
    }

    private void verifierMotDePasse(String motDePasse) {
        if (motDePasse == null || motDePasse.length() < LONGUEUR_MIN_MOT_DE_PASSE) {
            throw new BusinessException("Le mot de passe doit contenir au moins "
                    + LONGUEUR_MIN_MOT_DE_PASSE + " caractères.");
        }
        if (motDePasse.getBytes(StandardCharsets.UTF_8).length > LONGUEUR_MAX_MOT_DE_PASSE) {
            throw new BusinessException("Le mot de passe ne peut pas dépasser "
                    + LONGUEUR_MAX_MOT_DE_PASSE
                    + " octets (les caractères accentués comptent pour plusieurs octets).");
        }
    }

    private void verifierDisponibilite(String email, String identifiant) {
        // Un même login ne doit jamais désigner deux comptes : on vérifie
        // donc chaque valeur contre les deux colonnes uniques.
        if (utilisateurRepository.existsByEmailIgnoreCase(email)
                || utilisateurRepository.existsByIdentifiantIgnoreCase(email)) {
            throw new BusinessException("Cette adresse e-mail est déjà utilisée.");
        }
        if (utilisateurRepository.existsByIdentifiantIgnoreCase(identifiant)
                || utilisateurRepository.existsByEmailIgnoreCase(identifiant)) {
            throw new BusinessException("Cet identifiant est déjà utilisé.");
        }
    }

    private void verifierDisponibilitePourModification(String email, String identifiant, Long id) {
        if (estUtiliseParAutre(utilisateurRepository.findByEmailIgnoreCase(email), id)
                || estUtiliseParAutre(utilisateurRepository.findByIdentifiantIgnoreCase(email), id)) {
            throw new BusinessException("Cette adresse e-mail est déjà utilisée.");
        }
        if (estUtiliseParAutre(utilisateurRepository.findByIdentifiantIgnoreCase(identifiant), id)
                || estUtiliseParAutre(utilisateurRepository.findByEmailIgnoreCase(identifiant), id)) {
            throw new BusinessException("Cet identifiant est déjà utilisé.");
        }
    }

    private boolean estUtiliseParAutre(Optional<Utilisateur> existant, Long id) {
        return existant.filter(utilisateur -> !utilisateur.getId().equals(id)).isPresent();
    }

    private String normaliser(String valeur) {
        return valeur == null ? null : valeur.trim().toLowerCase(Locale.ROOT);
    }
}
