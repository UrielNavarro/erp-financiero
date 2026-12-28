/* static/js/reportes.js */

/**
 * Módulo de Reportes: reporte mensual y matriz por proveedor.
 *
 * El servidor calcula las sumas y el orden; este archivo solo presenta los resultados:
 *   - Solo consideran compras pagadas o pendientes.
 *   - La matriz muestra subtotales sin IVA, ordenados por subtotal anual descendente.
 *   - Los meses futuros sin actividad se muestran como "-".
 *
 * Las celdas se crean con textContent para que ningún dato se interprete como HTML.
 */

// ==========================================
// ESTADO DEL MÓDULO
// ==========================================

/** Filas de la Matriz de Proveedores ya descargadas; sobre ellas actúa el buscador local. */
let matrizProveedoresMemoria = [];

// ==========================================
// INICIALIZACIÓN
// ==========================================

/**
 * Prepara el módulo cada vez que su HTML se inyecta en pantalla: carga los años, enlaza los
 * eventos y descarga los reportes del año seleccionado.
 */
async function inicializarReportes() {
    await cargarAniosReportes();
    configurarEventosReportes();
    cargarReportes();
}

// Se ejecuta al inyectar el script por primera vez...
inicializarReportes();

// ...y cada vez que el usuario regresa al módulo desde el menú superior.
document.addEventListener('modulo-reportes-cargado', inicializarReportes);

/**
 * Llena el selector de año fiscal. Si la carga falla, ofrece el año en curso para mantener la
 * pantalla operativa.
 */
async function cargarAniosReportes() {
    let aniosDisponibles = [];

    try {
        aniosDisponibles = (await api.get('/reportes/anios-disponibles')) || [];
    } catch (error) {
        console.error('Error cargando años disponibles para reportes:', error);
    }

    Utils.poblarSelectorAnios(document.getElementById('filtro-anio-reportes'), aniosDisponibles, new Date().getFullYear());
}

/**
 * Enlaza el selector de año y el buscador de la matriz, que filtra en memoria.
 */
function configurarEventosReportes() {
    document.getElementById('filtro-anio-reportes').addEventListener('change', cargarReportes);
    document.getElementById('input-busqueda-matriz').addEventListener('input', renderizarMatrizProveedores);
}

// ==========================================
// CARGA DE DATOS
// ==========================================

/**
 * Descarga en paralelo ambos reportes del año seleccionado y los presenta.
 */
async function cargarReportes() {
    const anio = document.getElementById('filtro-anio-reportes').value;

    mostrarMensajeEnTablaReportes('tbody-reporte-mensual', 7, 'Cargando reporte...', 'text-muted py-4', true);
    mostrarMensajeEnTablaReportes('tbody-matriz-proveedores', 14, 'Cargando reporte...', 'text-muted py-4', true);

    try {
        const [reporteMensual, matriz] = await Promise.all([
            api.get(`/reportes/compras/mensual?anio=${anio}`),
            api.get(`/reportes/compras/matriz-proveedores?anio=${anio}&ordenarPorGastoDesc=true`)
        ]);

        renderizarReporteMensual(reporteMensual);

        matrizProveedoresMemoria = matriz || [];
        renderizarMatrizProveedores();

    } catch (error) {
        mostrarMensajeEnTablaReportes('tbody-reporte-mensual', 7, 'Error al cargar los datos. Intente nuevamente.', 'text-danger py-4', false);
        mostrarMensajeEnTablaReportes('tbody-matriz-proveedores', 14, 'Error al cargar los datos. Intente nuevamente.', 'text-danger py-4', false);
    }
}

// ==========================================
// UTILIDADES DE PRESENTACIÓN
// ==========================================

/**
 * Reemplaza el contenido de una tabla por una sola fila con un mensaje (cargando, error o sin resultados).
 *
 * @param {string} idCuerpoTabla - ID del <tbody>.
 * @param {number} columnas - Cuántas columnas ocupa el mensaje.
 */
function mostrarMensajeEnTablaReportes(idCuerpoTabla, columnas, mensaje, clases, conSpinner) {
    const cuerpoTabla = document.getElementById(idCuerpoTabla);
    cuerpoTabla.innerHTML = '';

    const fila = document.createElement('tr');
    const celda = document.createElement('td');
    celda.colSpan = columnas;
    celda.className = clases;

    if (conSpinner) {
        const spinner = document.createElement('span');
        spinner.className = 'spinner-border spinner-border-sm me-2';
        celda.appendChild(spinner);
    }

    celda.appendChild(document.createTextNode(mensaje));
    fila.appendChild(celda);
    cuerpoTabla.appendChild(fila);
}

/** Crea una celda de tabla con texto. Se usa textContent para que ningún dato se interprete como HTML. */
function crearCeldaReporte(texto, clases = '') {
    const celda = document.createElement('td');
    celda.className = clases;
    celda.textContent = texto;
    return celda;
}

/**
 * Indica si un mes es posterior al actual, considerando el año consultado y la fecha local del
 * navegador.
 */
function esMesFuturo(anioSeleccionado, mes) {
    const hoy = new Date();
    const anioActual = hoy.getFullYear();
    const mesActual = hoy.getMonth() + 1;
    const anio = Number(anioSeleccionado);

    if (anio > anioActual) return true;
    if (anio < anioActual) return false;
    return mes > mesActual;
}

/**
 * Devuelve "-" para celdas de meses futuros sin actividad y el valor formateado en otro caso.
 *
 * @param {number} valor - Valor de la celda.
 * @param {boolean} esPlaceholder - true si debe mostrarse "-".
 * @param {Function} formateador - Convierte el valor a texto.
 */
function formatearValorReporte(valor, esPlaceholder, formateador) {
    return esPlaceholder ? '-' : formateador(valor);
}

/** Formateador para conteos (compras, pendientes): se muestran tal cual, sin formato de moneda. */
function formatearCantidadReporte(valor) {
    return valor;
}

/**
 * Celda en rojo para pendientes y montos por pagar; en negritas cuando el valor es mayor que cero.
 */
function crearCeldaRoja(valor, esPlaceholder, formateador) {
    const celda = crearCeldaReporte(formatearValorReporte(valor, esPlaceholder, formateador), 'text-end text-danger');

    if (!esPlaceholder && valor > 0) {
        celda.classList.add('fw-bold');
    }
    return celda;
}

// ==========================================
// PESTAÑA: MENSUAL
// ==========================================

/**
 * Presenta las 12 filas mensuales que entrega el servidor (posición 0 = enero) y el total anual.
 *
 * @param {{meses: Object[], totales: Object}} reporte - Respuesta del reporte mensual.
 */
function renderizarReporteMensual(reporte) {
    const anioSeleccionado = document.getElementById('filtro-anio-reportes').value;
    const cuerpoTabla = document.getElementById('tbody-reporte-mensual');
    cuerpoTabla.innerHTML = '';

    reporte.meses.forEach((fila, indice) => {
        const mes = indice + 1;
        cuerpoTabla.appendChild(crearFilaMensual(fila, mes, anioSeleccionado));
    });

    cuerpoTabla.appendChild(crearFilaTotalAnual(reporte.totales));
}

/** Construye la fila de un mes. Un mes futuro sin compras se muestra con "-" en todas sus columnas. */
function crearFilaMensual(fila, mes, anioSeleccionado) {
    const esPlaceholder = esMesFuturo(anioSeleccionado, mes) && fila.cantidadCompras === 0;

    const filaMes = document.createElement('tr');
    filaMes.append(
        crearCeldaReporte(Utils.nombresMeses[mes - 1]),
        crearCeldaReporte(formatearValorReporte(fila.cantidadCompras, esPlaceholder, formatearCantidadReporte), 'text-end'),
        crearCeldaReporte(formatearValorReporte(fila.subtotal, esPlaceholder, Utils.formatearMoneda), 'text-end'),
        crearCeldaReporte(formatearValorReporte(fila.iva, esPlaceholder, Utils.formatearMoneda), 'text-end'),
        crearCeldaReporte(formatearValorReporte(fila.totalComprado, esPlaceholder, Utils.formatearMoneda), 'text-end'),
        crearCeldaRoja(fila.comprasPendientes, esPlaceholder, formatearCantidadReporte),
        crearCeldaRoja(fila.montoPorPagar, esPlaceholder, Utils.formatearMoneda)
    );
    return filaMes;
}

/**
 * Fila de totales anuales; siempre muestra valores reales.
 */
function crearFilaTotalAnual(totales) {
    const filaTotal = document.createElement('tr');
    filaTotal.className = 'border-top';

    filaTotal.append(
        crearCeldaReporte('Total Anual', 'fw-bold'),
        crearCeldaReporte(totales.cantidadCompras, 'text-end fw-bold'),
        crearCeldaReporte(Utils.formatearMoneda(totales.subtotal), 'text-end fw-bold'),
        crearCeldaReporte(Utils.formatearMoneda(totales.iva), 'text-end fw-bold'),
        crearCeldaReporte(Utils.formatearMoneda(totales.totalComprado), 'text-end fw-bold'),
        crearCeldaRoja(totales.comprasPendientes, false, formatearCantidadReporte),
        crearCeldaRoja(totales.montoPorPagar, false, Utils.formatearMoneda)
    );
    return filaTotal;
}

// ==========================================
// PESTAÑA: POR PROVEEDOR
// ==========================================

/**
 * Presenta la matriz aplicando el filtro local, sin alterar el orden recibido del servidor.
 */
function renderizarMatrizProveedores() {
    const anioSeleccionado = document.getElementById('filtro-anio-reportes').value;
    const cuerpoTabla = document.getElementById('tbody-matriz-proveedores');

    if (matrizProveedoresMemoria.length === 0) {
        mostrarMensajeEnTablaReportes('tbody-matriz-proveedores', 14, 'No se encontraron compras.', 'text-muted py-4 fw-bold', false);
        return;
    }

    const texto = document.getElementById('input-busqueda-matriz').value.trim().toLowerCase();
    const proveedoresFiltrados = texto
        ? matrizProveedoresMemoria.filter(proveedor => proveedor.proveedorNombre.toLowerCase().includes(texto))
        : matrizProveedoresMemoria;

    if (proveedoresFiltrados.length === 0) {
        mostrarMensajeEnTablaReportes('tbody-matriz-proveedores', 14, 'No se encontraron proveedores.', 'text-muted py-4 fw-bold', false);
        return;
    }

    cuerpoTabla.innerHTML = '';
    proveedoresFiltrados.forEach(proveedor => {
        cuerpoTabla.appendChild(crearFilaProveedorMatriz(proveedor, anioSeleccionado));
    });
}

/**
 * Construye la fila de un proveedor con sus 12 subtotales mensuales y el anual.
 */
function crearFilaProveedorMatriz(proveedor, anioSeleccionado) {
    const fila = document.createElement('tr');

    const celdaProveedor = crearCeldaReporte(proveedor.proveedorNombre, 'col-proveedor-sticky');
    celdaProveedor.title = proveedor.proveedorNombre;
    fila.appendChild(celdaProveedor);

    proveedor.gastosMensuales.forEach((subtotalDelMes, indice) => {
        const esPlaceholder = esMesFuturo(anioSeleccionado, indice + 1) && subtotalDelMes === 0;
        fila.appendChild(crearCeldaReporte(formatearValorReporte(subtotalDelMes, esPlaceholder, Utils.formatearMoneda), 'text-end'));
    });

    fila.appendChild(crearCeldaReporte(Utils.formatearMoneda(proveedor.gastoTotalAnual), 'text-end fw-bold'));
    return fila;
}
