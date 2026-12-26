package br.com.cobrai.validacao;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.core.io.ClassPathResource;

/** Regras para criar uma senha. Não vale para o login: lá, senha fora da regra é só senha errada. */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = SenhaNova.Validador.class)
public @interface SenhaNova {

    String message() default "";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validador implements ConstraintValidator<SenhaNova, String> {

        /** O BCrypt ignora tudo depois de 72 bytes: aceitar mais daria uma falsa segurança. */
        private static final int MAXIMO = 72;
        private static final Set<String> COMUNS = carregarComuns();

        @Override
        public boolean isValid(String senha, ConstraintValidatorContext contexto) {
            String problema = problema(senha);
            if (problema == null) {
                return true;
            }
            contexto.disableDefaultConstraintViolation();
            contexto.buildConstraintViolationWithTemplate(problema).addConstraintViolation();
            return false;
        }

        private static String problema(String senha) {
            if (senha == null || senha.isEmpty()) {
                return "Informe a senha.";
            }
            if (senha.length() < 8) {
                return "A senha deve ter pelo menos 8 caracteres.";
            }
            if (senha.getBytes(StandardCharsets.UTF_8).length > MAXIMO) {
                return "A senha é longa demais. Use até 72 caracteres; letras com acento contam em dobro.";
            }
            if (senha.isBlank() || COMUNS.contains(senha.toLowerCase(Locale.ROOT))) {
                return "Esta senha é muito comum. Escolha outra.";
            }
            return null;
        }

        private static Set<String> carregarComuns() {
            try {
                return new ClassPathResource("senhas-comuns.txt")
                        .getContentAsString(StandardCharsets.UTF_8)
                        .lines()
                        .filter(linha -> !linha.isBlank() && !linha.startsWith("#"))
                        .collect(Collectors.toUnmodifiableSet());
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }
}
