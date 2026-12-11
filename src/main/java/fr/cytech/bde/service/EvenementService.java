package fr.cytech.bde.service;

import fr.cytech.bde.domain.Evenement;
import fr.cytech.bde.domain.LigneTresorerie;
import fr.cytech.bde.domain.MembreBureau;
import fr.cytech.bde.domain.Utilisateur;
import fr.cytech.bde.domain.enums.StatutEvenement;
import fr.cytech.bde.domain.enums.StatutLigne;
import fr.cytech.bde.domain.enums.TypeLigne;
import fr.cytech.bde.repository.EvenementRepository;
import fr.cytech.bde.repository.LigneTresorerieRepository;
import fr.cytech.bde.repository.MembreBureauRepository;
import fr.cytech.bde.security.UtilisateurCourant;
import fr.cytech.bde.service.dto.BilanEvenement;
import fr.cytech.bde.service.exception.BusinessException;
import fr.cytech.bde.service.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Service
@Transactional(readOnly = true)
public class EvenementService {

    private final EvenementRepository evenementRepository;
    private final LigneTresorerieRepository ligneRepository;
    private final MembreBureauRepository membreRepository;
    private final UtilisateurService utilisateurService;
    private final UtilisateurCourant utilisateurCourant;

    public EvenementService(EvenementRepository evenementRepository,
                            LigneTresorerieRepository ligneRepository,
                            MembreBureauRepository membreRepository,
                            UtilisateurService utilisateurService,
                            UtilisateurCourant utilisateurCourant) {
        this.evenementRepository = evenementRepository;
        this.ligneRepository = ligneRepository;
        this.membreRepository = membreRepository;
        this.utilisateurService = utilisateurService;
        this.utilisateurCourant = utilisateurCourant;
    }

    public List<Evenement> rechercher(String recherche, StatutEvenement statut) {
        String terme = recherche == null ? "" : recherche.trim().toLowerCase(Locale.ROOT);
        return tous().stream()
                .filter(e -> statut == null || e.getStatut() == statut)
                .filter(e -> terme.isBlank()
                        || contient(e.getTitre(), terme)
                        || contient(e.getLieu(), terme)
                        || contient(e.getStatut().getLibelle(), terme))
                .toList();
    }

    public List<Evenement> tous() {
        return evenementRepository.findAccessiblesPour(utilisateurCourant.id());
    }

    public List<Evenement> prochains(int limite) {
        LocalDate aujourdHui = LocalDate.now();
        return tous().stream()
                .filter(e -> !e.getDate().isBefore(aujourdHui) && e.getStatut() != StatutEvenement.ANNULE)
                .sorted(Comparator.comparing(Evenement::getDate))
                .limit(limite)
                .toList();
    }

    public Evenement trouver(Long id) {
        return evenementRepository.findAccessibleParId(id, utilisateurCourant.id())
                .orElseThrow(() -> ResourceNotFoundException.pour("Événement", id));
    }

    @Transactional
    public Evenement creer(String titre, LocalDate date, String lieu, BigDecimal budgetPrevisionnel,
                           StatutEvenement statut) {
        Evenement evenement = new Evenement(
                titre.trim(),
                date,
                lieu.trim(),
                Montants.arrondir(budgetPrevisionnel),
                statut == null ? StatutEvenement.PLANIFIE : statut
        );
        evenement.setProprietaire(utilisateurCourant.utilisateur());
        return evenementRepository.save(evenement);
    }

    @Transactional
    public Evenement modifier(Long id, String titre, LocalDate date, String lieu,
                              BigDecimal budgetPrevisionnel, StatutEvenement statut) {
        Evenement evenement = trouver(id);
        evenement.setTitre(titre.trim());
        evenement.setDate(date);
        evenement.setLieu(lieu.trim());
        evenement.setBudgetPrevisionnel(Montants.arrondir(budgetPrevisionnel));
        evenement.setStatut(statut == null ? StatutEvenement.PLANIFIE : statut);
        return evenementRepository.save(evenement);
    }

    /**
     * La suppression est réservée au propriétaire. Elle est refusée dès qu'une
     * ligne validée existe. Les lignes non validées de tous les organisateurs
     * sont détachées pour préserver leur historique comptable.
     */
    @Transactional
    public void supprimer(Long id) {
        Evenement evenement = trouver(id);
        if (!estProprietaire(evenement)) {
            throw new BusinessException("Seul le propriétaire peut supprimer cet événement.");
        }
        if (ligneRepository.existsByEvenementIdAndStatut(id, StatutLigne.VALIDEE)) {
            throw new BusinessException(
                    "Impossible de supprimer cet événement : il contient des lignes de trésorerie validées. "
                            + "Rejetez ces lignes ou conservez l'événement.");
        }
        List<LigneTresorerie> lignes = ligneRepository
                .findByEvenementIdOrderByDateOperationDescIdDesc(id);
        lignes.forEach(ligne -> ligne.setEvenement(null));
        ligneRepository.flush();
        evenementRepository.delete(evenement);
    }

    @Transactional
    public Evenement ajouterOrganisateur(Long evenementId, Long membreId) {
        Evenement evenement = trouver(evenementId);
        MembreBureau membre = membreRepository.findById(membreId)
                .orElseThrow(() -> ResourceNotFoundException.pour("Membre", membreId));
        verifierMembreAjoutable(evenement, membre);
        evenement.ajouterOrganisateur(membre);
        return evenementRepository.save(evenement);
    }

    @Transactional
    public Evenement retirerOrganisateur(Long evenementId, Long membreId) {
        Evenement evenement = trouver(evenementId);
        MembreBureau membre = membreRepository.findById(membreId)
                .orElseThrow(() -> ResourceNotFoundException.pour("Membre", membreId));
        if (!evenement.getEquipeOrganisatrice().contains(membre)) {
            throw ResourceNotFoundException.pour("Organisateur", membreId);
        }
        evenement.retirerOrganisateur(membre);
        return evenementRepository.save(evenement);
    }

    /**
     * Invite un compte existant à devenir organisateur de l'événement.
     * L'invitation est ouverte à tous les participants : un organisateur peut
     * à son tour inviter un autre compte.
     */
    @Transactional
    public Evenement inviter(Long evenementId, String compte) {
        Evenement evenement = trouver(evenementId);
        if (compte == null || compte.isBlank()) {
            throw new BusinessException("Saisissez l'e-mail ou l'identifiant du compte à inviter.");
        }
        Utilisateur utilisateur = utilisateurService.trouverParLogin(compte)
                .orElseThrow(() -> new BusinessException(
                        "Aucun compte ne correspond à « " + compte.trim() + " »."));
        if (!utilisateur.isActif()) {
            throw new BusinessException("Ce compte est désactivé et ne peut pas être invité.");
        }
        if (evenement.getProprietaire() != null
                && evenement.getProprietaire().getId().equals(utilisateur.getId())) {
            throw new BusinessException("Le propriétaire est déjà organisateur de cet événement.");
        }
        boolean dejaInvite = evenement.getInvites().stream()
                .anyMatch(invite -> invite.getId().equals(utilisateur.getId()));
        if (dejaInvite) {
            throw new BusinessException("Ce compte est déjà invité à l'événement.");
        }
        evenement.ajouterInvite(utilisateur);
        return evenementRepository.save(evenement);
    }

    @Transactional
    public Evenement retirerInvite(Long evenementId, Long utilisateurId) {
        Evenement evenement = trouver(evenementId);
        if (evenement.getProprietaire() != null
                && evenement.getProprietaire().getId().equals(utilisateurId)) {
            throw new BusinessException("Le propriétaire ne peut pas être retiré de l'événement.");
        }
        Utilisateur invite = evenement.getInvites().stream()
                .filter(utilisateur -> utilisateur.getId().equals(utilisateurId))
                .findFirst()
                .orElseThrow(() -> ResourceNotFoundException.pour("Invité", utilisateurId));
        evenement.retirerInvite(invite);
        return evenementRepository.save(evenement);
    }

    /**
     * Propriétaire puis comptes invités, dans un ordre stable pour l'affichage.
     */
    public List<Utilisateur> participants(Evenement evenement) {
        List<Utilisateur> participants = new ArrayList<>();
        if (evenement.getProprietaire() != null) {
            participants.add(evenement.getProprietaire());
        }
        evenement.getInvites().stream()
                .sorted(Comparator.comparing(Utilisateur::getIdentifiant, String.CASE_INSENSITIVE_ORDER))
                .forEach(participants::add);
        return participants;
    }

    public boolean estProprietaire(Evenement evenement) {
        return evenement.getProprietaire() != null
                && evenement.getProprietaire().getId().equals(utilisateurCourant.id());
    }

    public BilanEvenement bilan(Long evenementId) {
        Evenement evenement = trouver(evenementId);
        BigDecimal recettes = Montants.nonNull(ligneRepository.sumMontantEvenement(
                evenementId, TypeLigne.RECETTE, StatutLigne.VALIDEE));
        BigDecimal depenses = Montants.nonNull(ligneRepository.sumMontantEvenement(
                evenementId, TypeLigne.DEPENSE, StatutLigne.VALIDEE));
        BigDecimal enAttente = Montants.nonNull(ligneRepository.sumMontantEvenementByStatut(
                evenementId, StatutLigne.EN_ATTENTE));
        BigDecimal budget = Montants.nonNull(evenement.getBudgetPrevisionnel());
        BigDecimal soldeNet = recettes.subtract(depenses);
        BigDecimal ecart = budget.subtract(depenses);

        int taux = 0;
        if (budget.signum() > 0) {
            taux = depenses.multiply(BigDecimal.valueOf(100))
                    .divide(budget, 0, RoundingMode.HALF_UP)
                    .min(BigDecimal.valueOf(100))
                    .intValue();
        } else if (depenses.signum() > 0) {
            taux = 100;
        }

        return new BilanEvenement(
                budget,
                recettes,
                depenses,
                enAttente,
                depenses,
                soldeNet,
                ecart,
                taux,
                ligneRepository.countByEvenementId(evenementId),
                ligneRepository.countByEvenementIdAndStatut(evenementId, StatutLigne.EN_ATTENTE)
        );
    }

    public long compter() {
        return evenementRepository.countAccessiblesPour(utilisateurCourant.id());
    }

    private void verifierMembreAjoutable(Evenement evenement, MembreBureau membre) {
        boolean possedeLeMembre = membre.getProprietaire() != null
                && membre.getProprietaire().getId().equals(utilisateurCourant.id());
        boolean dejaDansLEquipe = evenement.getEquipeOrganisatrice().stream()
                .anyMatch(organisateur -> organisateur.getId().equals(membre.getId()));
        if (!possedeLeMembre && !dejaDansLEquipe) {
            throw ResourceNotFoundException.pour("Membre", membre.getId());
        }
    }

    private boolean contient(String valeur, String terme) {
        return valeur != null && valeur.toLowerCase(Locale.ROOT).contains(terme);
    }
}
