package fr.cytech.bde.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Configuration centrale de la sécurité de l'application.
 *
 * <p>L'application est un outil de gestion interne : toutes les routes sont
 * privées, à l'exception de la page de connexion (servie sur {@code /}), des
 * ressources statiques indispensables au rendu de cette page et de la page
 * d'erreur. La page de connexion est également la page d'accueil lorsqu'un
 * visiteur n'est pas authentifié.</p>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /** Hachage fort des mots de passe (coût BCrypt par défaut : 10). */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // Verrouillage global : seuls les éléments nécessaires à la
                // connexion et au rendu des erreurs restent publics.
                .authorizeHttpRequests(autorisations -> autorisations
                        .requestMatchers("/", "/inscription", "/css/**", "/js/**", "/images/**",
                                "/favicon.ico", "/error").permitAll()
                        .anyRequest().authenticated())

                // Formulaire de connexion affiché sur la page d'accueil.
                // La protection CSRF reste active (valeur par défaut).
                .formLogin(connexion -> connexion
                        .loginPage("/")
                        .loginProcessingUrl("/connexion")
                        .defaultSuccessUrl("/", true)
                        .failureUrl("/?error")
                        .permitAll())

                // Déconnexion en POST pour bénéficier de la protection CSRF.
                .logout(deconnexion -> deconnexion
                        .logoutUrl("/deconnexion")
                        .logoutSuccessUrl("/?deconnexion")
                        .invalidateHttpSession(true)
                        .deleteCookies("JSESSIONID")
                        .permitAll())

                // Nouvel identifiant de session après authentification
                // (protection contre la fixation de session).
                .sessionManagement(session -> session
                        .sessionFixation(fixation -> fixation.migrateSession()));

        return http.build();
    }
}
