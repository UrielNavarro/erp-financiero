/* static/js/utils.js */

/**
 * Utilidades compartidas: formato, fechas, catálogos, alertas y paginación.
 */
const Utils = {

    // ==========================================
    // FORMATO DE DATOS
    // ==========================================

    /**
     * Formatea un número como moneda mexicana, siempre con 2 decimales (por ejemplo "$1,250.50").
     * Si el valor es nulo se muestra "$ 0.00".
     */
    formatearMoneda: (cantidad) => {
        if (cantidad === null || cantidad === undefined) return "$ 0.00";
        return new Intl.NumberFormat('es-MX', {
            style: 'currency',
            currency: 'MXN',
            minimumFractionDigits: 2,
            maximumFractionDigits: 2
        }).format(cantidad);
    },

    /**
     * Nombres de los meses (índice 0 = enero).
     */
    nombresMeses: [
        'Enero', 'Febrero', 'Marzo', 'Abril', 'Mayo', 'Junio',
        'Julio', 'Agosto', 'Septiembre', 'Octubre', 'Noviembre', 'Diciembre'
    ],

    // ==========================================
    // FECHAS (todas en hora LOCAL del usuario)
    // ==========================================

    /**
     * Convierte "YYYY-MM-DD" en una fecha a medianoche local. new Date('YYYY-MM-DD') la interpretaría
     * en UTC y, al oeste de Greenwich, correspondería al día anterior.
     *
     * @param {string} fechaString - Fecha en formato YYYY-MM-DD.
     * @returns {Date} Fecha a las 00:00 hora local.
     */
    parsearFechaLocal: (fechaString) => {
        const [anio, mes, dia] = fechaString.split('-').map(Number);
        const fecha = new Date(anio, mes - 1, dia);
        // La comparación es por día, sin horas.
        fecha.setHours(0, 0, 0, 0);
        return fecha;
    },

    /**
     * Fecha actual a medianoche local, comparable con parsearFechaLocal.
     */
    hoyLocal: () => {
        const hoy = new Date();
        hoy.setHours(0, 0, 0, 0);
        return hoy;
    },

    /**
     * Fecha local actual como "YYYY-MM-DD". No usa toISOString() porque esta devuelve la fecha
     * en UTC.
     */
    hoyLocalISO: () => {
        const hoy = Utils.hoyLocal();
        const anio = hoy.getFullYear();
        const mes = String(hoy.getMonth() + 1).padStart(2, '0');
        const dia = String(hoy.getDate()).padStart(2, '0');
        return `${anio}-${mes}-${dia}`;
    },

    /**
     * Convierte una fecha "YYYY-MM-DD" al formato corto DD-MMM (por ejemplo "03-may").
     */
    formatearFechaCorta: (fechaString) => {
        if (!fechaString) return "";
        const fecha = Utils.parsearFechaLocal(fechaString);
        return fecha.toLocaleDateString('es-MX', { day: '2-digit', month: 'short' })
                    .replace('.', '')
                    .toLowerCase();
    },

    /**
     * Calcula los días transcurridos desde la emisión y si la compra está vencida, lo que ocurre solo
     * después de la fecha límite. Math.round compensa los días de 23 o 25 horas por cambio de horario.
     *
     * @param {string} fechaEmision - Fecha de emisión (YYYY-MM-DD).
     * @param {string|null} fechaLimite - Fecha límite (YYYY-MM-DD), si aplica.
     * @returns {{dias: number, vencida: boolean}}
     */
    calcularDiasCorrientes: (fechaEmision, fechaLimite) => {
        const MILISEGUNDOS_POR_DIA = 1000 * 60 * 60 * 24;

        const hoy = Utils.hoyLocal();
        const emision = Utils.parsearFechaLocal(fechaEmision);
        const dias = Math.round((hoy - emision) / MILISEGUNDOS_POR_DIA);

        let vencida = false;
        if (fechaLimite) {
            vencida = hoy > Utils.parsearFechaLocal(fechaLimite);
        }

        return { dias, vencida };
    },

    /**
     * Formato común de una compra vencida para la tabla y el detalle.
     */
    formatearDiasVencida: (dias) => `${dias} (Vencida)`,

    // ==========================================
    // CATÁLOGOS Y SELECTORES
    // ==========================================

    /**
     * Llena un selector de años y elige el preferido o, si no está, el primero de la lista. Con un
     * catálogo vacío ofrece solo el preferido.
     *
     * @param {HTMLSelectElement} selectElement
     * @param {number[]} anios - Años disponibles.
     * @param {number} anioPreferido - Año a seleccionar por defecto.
     * @returns {number} Año seleccionado.
     */
    poblarSelectorAnios: (selectElement, anios, anioPreferido) => {
        selectElement.innerHTML = '';

        if (anios && anios.length > 0) {
            anios.forEach(anio => {
                const opt = document.createElement('option');
                opt.value = anio;
                opt.textContent = anio;
                selectElement.appendChild(opt);
            });

            const anioSeleccionado = anios.includes(anioPreferido) ? anioPreferido : anios[0];
            selectElement.value = anioSeleccionado;
            return anioSeleccionado;
        }

        selectElement.innerHTML = `<option value="${anioPreferido}">${anioPreferido}</option>`;
        return anioPreferido;
    },

    /**
     * Formas de pago: "value" coincide con el enum FormaPago y "label" es el texto visible.
     */
    catalogoFormaPago: [
        { value: 'EFECTIVO', label: 'EFECTIVO' },
        { value: 'CHEQUE_NOMINATIVO', label: 'CHEQUE' },
        { value: 'TRANSFERENCIA', label: 'TRANSFERENCIA' },
        { value: 'TARJETA_CREDITO', label: 'TC' },
        { value: 'TARJETA_DEBITO', label: 'TD' },
        { value: 'POR_DEFINIR', label: 'POR DEFINIR' },
        { value: 'OTRO', label: 'OTRO' }
    ],

    /**
     * Agrega las formas de pago a un <select>, conservando sus opciones previas.
     */
    poblarOpcionesFormaPago: (selectElement) => {
        if (!selectElement) return;
        Utils.catalogoFormaPago.forEach(op => {
            const opt = document.createElement('option');
            opt.value = op.value;
            opt.textContent = op.label;
            selectElement.appendChild(opt);
        });
    },

    /**
     * Descripciones del enum MetodoPago.
     */
    catalogoMetodoPago: {
        PUE: 'PUE (CONTADO)',
        PPD: 'PPD (CRÉDITO)'
    },

    // ==========================================
    // ALERTAS Y CONFIRMACIONES
    // ==========================================

    /**
     * Muestra una alerta SweetAlert con el estilo estándar del ERP.
     *
     * @param {string} titulo
     * @param {string} texto
     * @param {string} icono - 'warning' (por defecto), 'error', 'success' o 'info'.
     * @param {number|null} timer - Milisegundos tras los cuales se cierra sola (sin botón).
     */
    mostrarAlerta: (titulo, texto, icono = 'warning', timer = null) => {
        const config = {
            icon: icono,
            title: titulo,
            text: texto,
            confirmButtonColor: '#212529'
        };

        if (timer) {
            config.timer = timer;
            config.showConfirmButton = false;
        }

        Swal.fire(config);
    },

    /**
     * Diálogo de confirmación genérico (SweetAlert2): por ejemplo, antes de eliminar un registro.
     * Devuelve la promesa de Swal.fire; quien lo llama revisa "isConfirmed" para saber si el
     * usuario aceptó.
     *
     * @param {Object} opciones - { titulo, texto, icono, textoConfirmar, colorConfirmar, colorCancelar }
     */
    confirmarAccion: (opciones = {}) => {
        return Swal.fire({
            title: opciones.titulo || '¿Confirmar acción?',
            text: opciones.texto || '',
            icon: opciones.icono || 'warning',
            showCancelButton: true,
            confirmButtonColor: opciones.colorConfirmar || '#212529',
            cancelButtonColor: opciones.colorCancelar || '#6c757d',
            confirmButtonText: opciones.textoConfirmar || 'Sí, confirmar',
            cancelButtonText: 'Cancelar'
        });
    },

    // ==========================================
    // INTERACCIÓN Y PAGINACIÓN
    // ==========================================

    /**
     * Ejecuta la función cuando pasan "delay" milisegundos sin nuevas llamadas.
     */
    debounce: (func, delay = 500) => {
        let timeoutId;
        return (...args) => {
            clearTimeout(timeoutId);
            timeoutId = setTimeout(() => {
                func.apply(null, args);
            }, delay);
        };
    },

    /**
     * Dibuja los botones de paginación de Bootstrap a partir de la respuesta paginada del
     * backend.
     *
     * @param {Object} pageData - JSON paginado: { content: [...], page: { size, number, totalElements, totalPages } }.
     * @param {string} idUl - ID del <ul> donde van los botones.
     * @param {string} idInfo - ID del elemento donde va el texto "Mostrando del n al n...".
     * @param {Function} callbackFetch - Función a llamar al elegir una página (recibe el número de página, desde 0).
     */
    renderizarPaginacion: (pageData, idUl, idInfo, callbackFetch) => {
        const ul = document.getElementById(idUl);
        const info = document.getElementById(idInfo);

        if (!ul || !info) return;

        ul.innerHTML = '';
        info.innerHTML = '';

        if (!pageData || !pageData.page || pageData.page.totalElements === 0) {
            info.textContent = 'No hay registros para mostrar.';
            return;
        }

        const currentPage = pageData.page.number;
        const totalPages = pageData.page.totalPages;
        const pageSize = pageData.page.size;
        const totalElements = pageData.page.totalElements;

        const inicio = (currentPage * pageSize) + 1;
        const fin = Math.min(inicio + pageSize - 1, totalElements);
        info.textContent = `Mostrando del ${inicio} al ${fin} de ${totalElements} registros`;

        // Evita repetir la construcción del <li> en cada botón de navegación.
        const crearBotonNavegacion = (etiquetaHtml, ariaLabel, deshabilitado, pagina) => {
            const li = document.createElement('li');
            li.className = `page-item ${deshabilitado ? 'disabled' : ''}`;
            li.innerHTML = `<a class="page-link" href="#" aria-label="${ariaLabel}">${etiquetaHtml}</a>`;
            if (!deshabilitado) {
                li.onclick = (e) => { e.preventDefault(); callbackFetch(pagina); };
            }
            return li;
        };

        const esPrimeraPagina = currentPage === 0;
        const esUltimaPagina = currentPage >= totalPages - 1;

        ul.appendChild(crearBotonNavegacion('&laquo;&laquo;', 'Ir al inicio', esPrimeraPagina, 0));
        ul.appendChild(crearBotonNavegacion('&laquo;', 'Anterior', esPrimeraPagina, currentPage - 1));

        // Ventana de páginas: 2 atrás y 2 adelante de la actual.
        const startPage = Math.max(0, currentPage - 2);
        const endPage = Math.min(totalPages - 1, currentPage + 2);

        for (let i = startPage; i <= endPage; i++) {
            const li = document.createElement('li');
            li.className = `page-item ${i === currentPage ? 'active' : ''}`;
            li.innerHTML = `<a class="page-link" href="#">${i + 1}</a>`;
            li.onclick = (e) => { e.preventDefault(); callbackFetch(i); };
            ul.appendChild(li);
        }

        ul.appendChild(crearBotonNavegacion('&raquo;', 'Siguiente', esUltimaPagina, currentPage + 1));
        ul.appendChild(crearBotonNavegacion('&raquo;&raquo;', 'Ir al final', esUltimaPagina, totalPages - 1));
    }
};
