package br.com.cobrai.validacao;

import br.com.cobrai.model.Telefone;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Aceita null (campo opcional) ou um telefone que Telefone.normalizar entenda. */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = TelefoneValido.Validador.class)
public @interface TelefoneValido {

    String message() default "Informe um telefone com DDD, como (11) 98765-4321.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validador implements ConstraintValidator<TelefoneValido, String> {

        @Override
        public boolean isValid(String telefone, ConstraintValidatorContext contexto) {
            return telefone == null || (telefone.length() <= 30 && Telefone.normalizar(telefone).isPresent());
        }
    }
}
