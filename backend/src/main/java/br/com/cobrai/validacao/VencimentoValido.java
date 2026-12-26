package br.com.cobrai.validacao;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.time.LocalDate;

/** Limita o vencimento a datas plausíveis: pega erros de digitação como o ano 0206. */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = VencimentoValido.Validador.class)
public @interface VencimentoValido {

    String message() default "Informe um vencimento entre 01/01/2000 e 31/12/2100.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validador implements ConstraintValidator<VencimentoValido, LocalDate> {

        @Override
        public boolean isValid(LocalDate data, ConstraintValidatorContext contexto) {
            // Ausência é assunto do @NotNull.
            return data == null || (data.getYear() >= 2000 && data.getYear() <= 2100);
        }
    }
}
