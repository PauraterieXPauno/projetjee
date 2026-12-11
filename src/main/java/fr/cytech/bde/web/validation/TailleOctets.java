package fr.cytech.bde.web.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Vérifie qu'une chaîne ne dépasse pas un nombre d'octets une fois encodée
 * en UTF-8.
 *
 * <p>BCrypt limite les mots de passe à 72 octets : une simple limite en
 * caractères laisserait passer des mots de passe accentués trop longs.</p>
 */
@Documented
@Constraint(validatedBy = TailleOctetsValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface TailleOctets {

    int max();

    String message() default "La valeur ne peut pas dépasser {max} octets.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
