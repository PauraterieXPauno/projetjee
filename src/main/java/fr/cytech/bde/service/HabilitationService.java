package fr.cytech.bde.service;

import fr.cytech.bde.domain.Habilitation;
import fr.cytech.bde.domain.MembreBureau;
import fr.cytech.bde.repository.HabilitationRepository;
import fr.cytech.bde.repository.MembreBureauRepository;
import fr.cytech.bde.security.UtilisateurCourant;
import fr.cytech.bde.service.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

@Service
@Transactional(readOnly = true)
public class HabilitationService {

    private final MembreBureauRepository membreRepository;
    private final HabilitationRepository habilitationRepository;
    private final UtilisateurCourant utilisateurCourant;

    public HabilitationService(MembreBureauRepository membreRepository,
                               HabilitationRepository habilitationRepository,
                               UtilisateurCourant utilisateurCourant) {
        this.membreRepository = membreRepository;
        this.habilitationRepository = habilitationRepository;
        this.utilisateurCourant = utilisateurCourant;
    }

    public Habilitation trouverParMembre(Long membreId) {
        return trouverMembre(membreId).getHabilitation();
    }

    /**
     * Crée l'habilitation si elle n'existe pas, sinon la met à jour.
     * La relation 1-1 est portée par MembreBureau (cascade + orphanRemoval).
     */
    @Transactional
    public Habilitation enregistrer(Long membreId, BigDecimal plafondDepense, boolean actif,
                                    LocalDate dateAttribution) {
        MembreBureau membre = trouverMembre(membreId);

        Habilitation habilitation = membre.getHabilitation();
        if (habilitation == null) {
            habilitation = new Habilitation();
            membre.setHabilitation(habilitation);
        }
        habilitation.setPlafondDepense(Montants.arrondir(plafondDepense));
        habilitation.setActif(actif);
        habilitation.setDateAttribution(dateAttribution == null ? LocalDate.now() : dateAttribution);
        return habilitationRepository.save(habilitation);
    }

    @Transactional
    public void dissocier(Long membreId) {
        MembreBureau membre = trouverMembre(membreId);
        if (membre.getHabilitation() != null) {
            membre.setHabilitation(null);
            membreRepository.save(membre);
        }
    }

    public boolean estAutorise(MembreBureau membre, BigDecimal montant) {
        Habilitation habilitation = membre.getHabilitation();
        return habilitation != null
                && habilitation.isActif()
                && habilitation.getPlafondDepense() != null
                && montant != null
                && montant.compareTo(habilitation.getPlafondDepense()) <= 0;
    }

    private MembreBureau trouverMembre(Long membreId) {
        return membreRepository.findByIdAndProprietaireId(membreId, utilisateurCourant.id())
                .orElseThrow(() -> ResourceNotFoundException.pour("Membre", membreId));
    }
}
