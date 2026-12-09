package fr.cytech.bde.security;

import fr.cytech.bde.domain.Utilisateur;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collection;
import java.util.List;

/**
 * Representation du compte connecté dans le contexte Spring Security.
 *
 * <p>Les données sont copiées depuis l'entité afin de ne pas conserver une
 * entité JPA dans la session HTTP.</p>
 */
public final class UtilisateurPrincipal implements UserDetails, Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private static final List<GrantedAuthority> AUTHORITIES =
            List.of(new SimpleGrantedAuthority("ROLE_USER"));

    private final Long id;
    private final String email;
    private final String identifiant;
    private final String motDePasseHash;
    private final boolean actif;

    private UtilisateurPrincipal(Long id, String email, String identifiant,
                                 String motDePasseHash, boolean actif) {
        this.id = id;
        this.email = email;
        this.identifiant = identifiant;
        this.motDePasseHash = motDePasseHash;
        this.actif = actif;
    }

    public static UtilisateurPrincipal depuis(Utilisateur utilisateur) {
        return new UtilisateurPrincipal(
                utilisateur.getId(),
                utilisateur.getEmail(),
                utilisateur.getIdentifiant(),
                utilisateur.getMotDePasseHash(),
                utilisateur.isActif()
        );
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getIdentifiant() {
        return identifiant;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return AUTHORITIES;
    }

    @Override
    public String getPassword() {
        return motDePasseHash;
    }

    @Override
    public String getUsername() {
        return identifiant;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return actif;
    }
}
