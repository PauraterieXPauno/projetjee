package fr.cytech.bde.web.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.nio.charset.StandardCharsets;

public class TailleOctetsValidator implements ConstraintValidator<TailleOctets, CharSequence> {

    private int max;

    @Override
    public void initialize(TailleOctets annotation) {
        this.max = annotation.max();
    }

    @Override
    public boolean isValid(CharSequence valeur, ConstraintValidatorContext contexte) {
        return valeur == null
                || valeur.toString().getBytes(StandardCharsets.UTF_8).length <= max;
    }
}
