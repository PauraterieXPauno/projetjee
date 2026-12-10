package fr.cytech.bde.service;

import fr.cytech.bde.domain.DocumentAdmin;
import fr.cytech.bde.domain.DossierAdmin;
import fr.cytech.bde.domain.MembreBureau;
import fr.cytech.bde.domain.enums.StatutDocument;
import fr.cytech.bde.domain.enums.TypeDocument;
import fr.cytech.bde.repository.DocumentAdminRepository;
import fr.cytech.bde.repository.DossierAdminRepository;
import fr.cytech.bde.repository.EvenementRepository;
import fr.cytech.bde.repository.LigneTresorerieRepository;
import fr.cytech.bde.repository.MembreBureauRepository;
import fr.cytech.bde.security.UtilisateurCourant;
import fr.cytech.bde.service.StockageFichierService.FichierStocke;
import fr.cytech.bde.service.dto.FichierDocument;
import fr.cytech.bde.service.exception.BusinessException;
import fr.cytech.bde.service.exception.ResourceNotFoundException;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class DocumentService {

    private final DocumentAdminRepository documentRepository;
    private final DossierAdminRepository dossierRepository;
    private final MembreBureauRepository membreRepository;
    private final LigneTresorerieRepository ligneRepository;
    private final EvenementRepository evenementRepository;
    private final StockageFichierService stockageFichier;
    private final UtilisateurCourant utilisateurCourant;

    public DocumentService(DocumentAdminRepository documentRepository,
                           DossierAdminRepository dossierRepository,
                           MembreBureauRepository membreRepository,
                           LigneTresorerieRepository ligneRepository,
                           EvenementRepository evenementRepository,
                           StockageFichierService stockageFichier,
                           UtilisateurCourant utilisateurCourant) {
        this.documentRepository = documentRepository;
        this.dossierRepository = dossierRepository;
        this.membreRepository = membreRepository;
        this.ligneRepository = ligneRepository;
        this.evenementRepository = evenementRepository;
        this.stockageFichier = stockageFichier;
        this.utilisateurCourant = utilisateurCourant;
    }

    public List<DocumentAdmin> rechercher(String recherche, TypeDocument type,
                                          StatutDocument statut, Long dossierId) {
        String terme = recherche == null ? "" : recherche.trim().toLowerCase(Locale.ROOT);
        return tous().stream()
                .filter(d -> type == null || d.getType() == type)
                .filter(d -> statut == null || d.getStatut() == statut)
                .filter(d -> dossierId == null || (d.getDossier() != null && dossierId.equals(d.getDossier().getId())))
                .filter(d -> terme.isBlank()
                        || contient(d.getTitre(), terme)
                        || contient(d.getReference(), terme)
                        || contient(d.getDossier() == null ? null : d.getDossier().getNom(), terme))
                .toList();
    }

    public List<DocumentAdmin> tous() {
        return documentRepository.findByProprietaireIdOrderByDateCreationDescIdDesc(
                utilisateurCourant.id());
    }

    public List<DocumentAdmin> documentsSansDossier() {
        return documentRepository.findByProprietaireIdAndDossierIsNullOrderByDateCreationDescIdDesc(
                utilisateurCourant.id());
    }

    public List<DocumentAdmin> documentsDuDossier(Long dossierId) {
        verifierDossier(dossierId);
        return documentRepository.findByProprietaireIdAndDossierIdOrderByDateCreationDescIdDesc(
                utilisateurCourant.id(), dossierId);
    }

    /**
     * Documents proposés pour justifier une ligne d'un événement : les
     * documents du compte courant et ceux déjà utilisés dans l'événement, y
     * compris lorsqu'ils appartiennent à un autre organisateur.
     */
    public List<DocumentAdmin> documentsPourEvenement(Long evenementId) {
        evenementRepository.findAccessibleParId(evenementId, utilisateurCourant.id())
                .orElseThrow(() -> ResourceNotFoundException.pour("Événement", evenementId));
        Map<Long, DocumentAdmin> documents = new LinkedHashMap<>();
        tous().forEach(document -> documents.put(document.getId(), document));
        ligneRepository.findByEvenementIdOrderByDateOperationDescIdDesc(evenementId)
                .forEach(ligne -> {
                    DocumentAdmin justificatif = ligne.getDocumentJustificatif();
                    if (justificatif != null) {
                        documents.put(justificatif.getId(), justificatif);
                    }
                });
        return trierDocuments(documents);
    }

    public DocumentAdmin trouver(Long id) {
        return documentRepository.findByIdAndProprietaireId(id, utilisateurCourant.id())
                .orElseThrow(() -> ResourceNotFoundException.pour("Document", id));
    }

    @Transactional
    public DocumentAdmin creer(String titre, TypeDocument type, String reference,
                               LocalDate dateCreation, Long dossierId) {
        return creer(titre, type, reference, dateCreation, dossierId, null);
    }

    @Transactional
    public DocumentAdmin creer(String titre, TypeDocument type, String reference,
                               LocalDate dateCreation, Long dossierId, MultipartFile fichier) {
        FichierStocke fichierStocke = null;
        try {
            DocumentAdmin document = new DocumentAdmin(
                    titre.trim(),
                    type,
                    nettoyer(reference),
                    dateCreation == null ? LocalDate.now() : dateCreation
            );
            document.setStatut(StatutDocument.BROUILLON);
            document.setProprietaire(utilisateurCourant.utilisateur());
            document.setDossier(dossierId == null ? null : verifierDossier(dossierId));
            if (fichier != null && !fichier.isEmpty()) {
                fichierStocke = stockageFichier.enregistrer(fichier);
                appliquerFichier(document, fichierStocke);
            }
            return documentRepository.saveAndFlush(document);
        } catch (RuntimeException exception) {
            if (fichierStocke != null) {
                stockageFichier.supprimer(fichierStocke.nomStocke());
            }
            throw exception;
        }
    }

    @Transactional
    public DocumentAdmin creerComplet(String titre, TypeDocument type, String reference,
                                      LocalDate dateCreation, Long dossierId, Set<Long> relecteurIds) {
        DocumentAdmin document = creer(titre, type, reference, dateCreation, dossierId);
        appliquerRelecteurs(document, relecteurIds);
        return documentRepository.save(document);
    }

    @Transactional
    public DocumentAdmin modifier(Long id, String titre, TypeDocument type, String reference,
                                  LocalDate dateCreation, Long dossierId) {
        return modifier(id, titre, type, reference, dateCreation, dossierId, null);
    }

    @Transactional
    public DocumentAdmin modifier(Long id, String titre, TypeDocument type, String reference,
                                  LocalDate dateCreation, Long dossierId, MultipartFile fichier) {
        DocumentAdmin document = trouver(id);
        FichierStocke fichierStocke = null;
        String ancienNomStocke = document.getNomFichierStocke();
        try {
            appliquerChamps(document, titre, type, reference, dateCreation, dossierId);
            if (fichier != null && !fichier.isEmpty()) {
                fichierStocke = stockageFichier.enregistrer(fichier);
                appliquerFichier(document, fichierStocke);
            }
            DocumentAdmin enregistre = documentRepository.saveAndFlush(document);
            if (fichierStocke != null) {
                stockageFichier.supprimer(ancienNomStocke);
            }
            return enregistre;
        } catch (RuntimeException exception) {
            if (fichierStocke != null) {
                stockageFichier.supprimer(fichierStocke.nomStocke());
            }
            throw exception;
        }
    }

    @Transactional
    public DocumentAdmin modifierComplet(Long id, String titre, TypeDocument type, String reference,
                                         LocalDate dateCreation, Long dossierId,
                                         StatutDocument statutCible, Set<Long> relecteurIds) {
        DocumentAdmin document = trouver(id);
        appliquerChamps(document, titre, type, reference, dateCreation, dossierId);
        if (statutCible != null) {
            appliquerTransition(document, statutCible);
        }
        appliquerRelecteurs(document, relecteurIds);
        return documentRepository.save(document);
    }

    /**
     * Le cycle de vie est strictement séquentiel :
     * BROUILLON -> EN_VALIDATION -> VALIDE -> ARCHIVE.
     */
    @Transactional
    public DocumentAdmin changerStatut(Long id, StatutDocument cible) {
        DocumentAdmin document = trouver(id);
        appliquerTransition(document, cible);
        return documentRepository.save(document);
    }

    @Transactional
    public DocumentAdmin associerDossier(Long documentId, Long dossierId) {
        DocumentAdmin document = trouver(documentId);
        document.setDossier(verifierDossier(dossierId));
        return documentRepository.save(document);
    }

    @Transactional
    public DocumentAdmin dissocierDossier(Long documentId) {
        DocumentAdmin document = trouver(documentId);
        document.setDossier(null);
        return documentRepository.save(document);
    }

    @Transactional
    public DocumentAdmin ajouterRelecteur(Long documentId, Long membreId) {
        DocumentAdmin document = trouver(documentId);
        document.ajouterRelecteur(verifierMembre(membreId));
        return documentRepository.save(document);
    }

    @Transactional
    public DocumentAdmin retirerRelecteur(Long documentId, Long membreId) {
        DocumentAdmin document = trouver(documentId);
        document.retirerRelecteur(verifierMembre(membreId));
        return documentRepository.save(document);
    }

    @Transactional
    public DocumentAdmin remplacerRelecteurs(Long documentId, Set<Long> membreIds) {
        DocumentAdmin document = trouver(documentId);
        appliquerRelecteurs(document, membreIds);
        return documentRepository.save(document);
    }

    public FichierDocument trouverFichier(Long id) {
        DocumentAdmin document = documentRepository.findByIdAndProprietaireId(id, utilisateurCourant.id())
                .orElseGet(() -> {
                    if (ligneRepository.countDocumentJustificatifDansEvenementAccessible(
                            id, utilisateurCourant.id()) > 0) {
                        return documentRepository.findById(id)
                                .orElseThrow(() -> ResourceNotFoundException.pour("Document", id));
                    }
                    throw ResourceNotFoundException.pour("Document", id);
                });
        if (!document.isFichierPresent()) {
            throw new BusinessException("Ce document ne possède pas de fichier joint.");
        }
        Resource ressource = stockageFichier.charger(document.getNomFichierStocke());
        long taille = document.getTailleFichier() == null ? 0L : document.getTailleFichier();
        return new FichierDocument(
                ressource,
                document.getNomFichierOriginal(),
                document.getTypeMime(),
                taille
        );
    }

    @Transactional
    public DocumentAdmin supprimerFichier(Long id) {
        DocumentAdmin document = trouver(id);
        if (!document.isFichierPresent()) {
            throw new BusinessException("Ce document ne possède pas de fichier joint.");
        }
        String nomStocke = document.getNomFichierStocke();
        document.detacherFichier();
        DocumentAdmin enregistre = documentRepository.saveAndFlush(document);
        stockageFichier.supprimer(nomStocke);
        return enregistre;
    }

    @Transactional
    public void supprimer(Long id) {
        DocumentAdmin document = trouver(id);
        if (ligneRepository.existsByDocumentJustificatifId(id)) {
            throw new BusinessException(
                    "Impossible de supprimer ce document : il sert de justificatif à des lignes de trésorerie.");
        }
        String nomStocke = document.getNomFichierStocke();
        documentRepository.delete(document);
        documentRepository.flush();
        stockageFichier.supprimer(nomStocke);
    }

    public long compter() {
        return documentRepository.countByProprietaireId(utilisateurCourant.id());
    }

    private List<DocumentAdmin> trierDocuments(Map<Long, DocumentAdmin> documents) {
        return documents.values().stream()
                .sorted(Comparator.comparing(DocumentAdmin::getDateCreation).reversed()
                        .thenComparing(DocumentAdmin::getId, Comparator.reverseOrder()))
                .toList();
    }

    private DossierAdmin verifierDossier(Long dossierId) {
        return dossierRepository.findByIdAndProprietaireId(dossierId, utilisateurCourant.id())
                .orElseThrow(() -> ResourceNotFoundException.pour("Dossier", dossierId));
    }

    private MembreBureau verifierMembre(Long membreId) {
        return membreRepository.findByIdAndProprietaireId(membreId, utilisateurCourant.id())
                .orElseThrow(() -> ResourceNotFoundException.pour("Membre", membreId));
    }

    private boolean contient(String valeur, String terme) {
        return valeur != null && valeur.toLowerCase(Locale.ROOT).contains(terme);
    }

    private void appliquerChamps(DocumentAdmin document, String titre, TypeDocument type, String reference,
                                 LocalDate dateCreation, Long dossierId) {
        document.setTitre(titre.trim());
        document.setType(type);
        document.setReference(nettoyer(reference));
        document.setDateCreation(dateCreation == null ? document.getDateCreation() : dateCreation);
        document.setDossier(dossierId == null ? null : verifierDossier(dossierId));
    }

    private void appliquerFichier(DocumentAdmin document, FichierStocke fichierStocke) {
        document.attacherFichier(
                fichierStocke.nomOriginal(),
                fichierStocke.nomStocke(),
                fichierStocke.typeMime(),
                fichierStocke.taille()
        );
    }

    private void appliquerTransition(DocumentAdmin document, StatutDocument cible) {
        StatutDocument actuel = document.getStatut();
        if (cible == null) {
            throw new BusinessException("Le statut cible est obligatoire.");
        }
        if (cible == actuel) {
            return;
        }
        if (actuel.suivant() != cible) {
            throw new BusinessException(
                    "Transition de statut interdite : " + actuel.getLibelle()
                            + " -> " + cible.getLibelle() + ". Seule l'étape suivante est autorisée.");
        }
        document.setStatut(cible);
    }

    private void appliquerRelecteurs(DocumentAdmin document, Set<Long> membreIds) {
        if (membreIds == null) {
            return;
        }
        List<MembreBureau> actuels = List.copyOf(document.getRelecteurs());
        actuels.forEach(document::retirerRelecteur);
        membreIds.forEach(membreId -> document.ajouterRelecteur(verifierMembre(membreId)));
    }

    private String nettoyer(String valeur) {
        return valeur == null || valeur.isBlank() ? null : valeur.trim();
    }
}
