package com.erpfinanciero.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Reloj de negocio de la aplicación.
 *
 * <p>{@code LocalDate.now()} usa la zona horaria del servidor, que puede diferir de la del negocio
 * y adelantar o atrasar la fecha actual. Esto afectaría reglas como la fecha máxima de pago o el
 * año fiscal por defecto. Por ello, las clases que necesitan la fecha actual inyectan este
 * {@link Clock}.</p>
 *
 * <p>La zona se configura con {@code app.zona-horaria}; por defecto es
 * {@code America/Mexico_City}.</p>
 */
@Configuration
public class ZonaHorariaConfig {

    /**
     * Crea el reloj anclado a la zona horaria de negocio. Un identificador inválido impide el
     * arranque, lo que evita operar con fechas incorrectas.
     */
    @Bean
    public Clock reloj(@Value("${app.zona-horaria:America/Mexico_City}") String zonaHoraria) {
        return Clock.system(ZoneId.of(zonaHoraria));
    }
}
