package com.erpfinanciero;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.web.config.EnableSpringDataWebSupport;

/**
 * Punto de entrada de ERP Financiero Modular.
 *
 * <p>{@code PageSerializationMode.VIA_DTO} fija una estructura JSON estable para las respuestas
 * paginadas: {@code { content: [...], page: { size, number, totalElements, totalPages } }}.
 * El frontend ({@code Utils.renderizarPaginacion}) depende de ese contrato.</p>
 */
@SpringBootApplication
@EnableSpringDataWebSupport(pageSerializationMode = EnableSpringDataWebSupport.PageSerializationMode.VIA_DTO)
public class ErpFinancieroApplication {

	public static void main(String[] args) {
		SpringApplication.run(ErpFinancieroApplication.class, args);
	}
}
