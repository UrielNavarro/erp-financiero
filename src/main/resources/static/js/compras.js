/* static/js/compras.js */

/**
 * Módulo de Compras: catálogo, filtros, alta, detalle, edición, baja y adjuntos.
 *
 * El modal opera en tres modos: 'crear', 'detalle' (solo lectura) y 'editar'.
 *
 * Las validaciones de este archivo anticipan las del backend para dar respuesta inmediata; el
 * servidor siempre valida y recalcula.
 */

// ==========================================
// 1. ESTADO Y CONSTANTES DEL MÓDULO
// ==========================================

/** Qué muestra el modal en cada modo: título, si los campos son de solo lectura y qué botones se ven. */
const MODOS_COMPRA = {
    crear:   { titulo: 'Nueva Compra',      soloLectura: false, botones: ['btn-cmp-guardar'] },
    detalle: { titulo: 'Detalle de Compra', soloLectura: true,  botones: ['btn-cmp-eliminar', 'btn-cmp-editar'] },
    editar:  { titulo: 'Editar Compra',     soloLectura: false, botones: ['btn-cmp-cancelar', 'btn-cmp-guardar'] }
};

/** Todos los botones del pie del modal que se muestran u ocultan según el modo. */
const BOTONES_MODAL_COMPRA = ['btn-cmp-eliminar', 'btn-cmp-cancelar', 'btn-cmp-editar', 'btn-cmp-guardar'];

/** Colores de la tabla por estatus: el color del texto y la esquina de semáforo (ver style.css). */
const ESTILOS_ESTATUS = {
    PAGADA:    { color: 'text-success',   esquina: 'pagada' },
    PENDIENTE: { color: 'text-warning',   esquina: 'pendiente' },
    CANCELADA: { color: 'text-secondary', esquina: 'cancelada' }
};

/**
 * Importe máximo admitido (13 enteros y 2 decimales), igual al límite del backend.
 */
const MONTO_MAXIMO_COMPRA = 9999999999999.99;

/**
 * Traduce la columna de la interfaz a la propiedad de la entidad que Spring Data usa para
 * ordenar.
 */
const MAPA_RUTA_ORDENAMIENTO = {
    fechaEmision: 'fechaEmision',
    total: 'detalleFinanciero.total'
};

let contextAnioFiscal = new Date().getFullYear();

let modalCompraInstancia = null;
let modoCompraActual = 'crear';

/** Proveedores del filtro: activos e inactivos con compras activas. */
let proveedoresParaFiltro = [];

/** Proveedores activos, base del selector del formulario. */
let proveedoresActivosParaFormulario = [];

/**
 * Instancias de Tom Select; se recrean porque el HTML se vuelve a inyectar al entrar al módulo.
 */
let tomSelectFiltroProveedor = null;
let tomSelectCompraProveedor = null;

/**
 * Estado inicial de los adjuntos.
 */
function estadoArchivosVacio() {
    return {
        pdf: { existeEnBackend: false, archivoNuevo: null, marcadoParaEliminar: false },
        xml: { existeEnBackend: false, archivoNuevo: null, marcadoParaEliminar: false }
    };
}

/**
 * Estado de los adjuntos. Además del archivo seleccionado, registra los existentes en el
 * servidor y las eliminaciones sin reemplazo.
 */
let estadoArchivos = estadoArchivosVacio();

/**
 * Cada columna conserva su última dirección y solo una está activa. Flecha arriba indica orden
 * descendente; flecha abajo, ascendente.
 */
let ordenamiento = {
    fechaEmision: { direccion: 'desc', activa: true },
    total: { direccion: 'desc', activa: false }
};

// ==========================================
// 2. INICIALIZACIÓN
// ==========================================

/**
 * Inicializa el módulo cada vez que se inyecta su HTML. Los eventos se enlazan después de cargar
 * los catálogos.
 */
async function inicializarCompras() {
    await cargarFiltrosIniciales();
    configurarModalCompra();
    configurarListenersFiltros();
    configurarBotonesCompra();
    configurarListenersFormularioCompra();
    actualizarIconosOrdenamiento();
    cargarPaginaCompras(0);
}

// Se ejecuta al inyectar el script por primera vez...
inicializarCompras();

// ...y cada vez que el usuario regresa al módulo desde el menú superior.
document.addEventListener('modulo-compras-cargado', inicializarCompras);

/**
 * Carga en paralelo los catálogos y construye los selectores. Si una carga falla, se crean con
 * listas vacías para mantener la pantalla operativa.
 */
async function cargarFiltrosIniciales() {
    let aniosDisponibles = [];

    try {
        const [respuestaAnios, respuestaProveedoresFiltro, respuestaProveedoresActivos] = await Promise.all([
            api.get('/reportes/anios-disponibles'),
            api.get('/proveedores/combo-filtro-compras'),
            api.get('/proveedores/activos-combo')
        ]);

        aniosDisponibles = respuestaAnios || [];
        proveedoresParaFiltro = respuestaProveedoresFiltro || [];
        proveedoresActivosParaFormulario = respuestaProveedoresActivos || [];
    } catch (error) {
        console.error('Error inicializando filtros de compras:', error);
    }

    // Selector de años, compartido con el módulo de Reportes.
    contextAnioFiscal = Utils.poblarSelectorAnios(document.getElementById('filtro-anio'), aniosDisponibles, contextAnioFiscal);

    // Forma de Pago: ambos selectores se llenan del mismo catálogo para que coincidan con el enum del backend.
    Utils.poblarOpcionesFormaPago(document.getElementById('filtro-forma'));
    Utils.poblarOpcionesFormaPago(document.getElementById('cmp-forma-pago'));

    tomSelectFiltroProveedor = crearSelectorProveedor(
        document.getElementById('filtro-proveedor'), tomSelectFiltroProveedor, proveedoresParaFiltro, true);

    tomSelectCompraProveedor = crearSelectorProveedor(
        document.getElementById('cmp-proveedor'), tomSelectCompraProveedor, proveedoresActivosParaFormulario, false);
}

/** Crea el modal de Bootstrap (sin cierre accidental) y limpia el formulario cada vez que se cierra. */
function configurarModalCompra() {
    const elementoModal = document.getElementById('modal-compra');

    modalCompraInstancia = new bootstrap.Modal(elementoModal, { backdrop: 'static', keyboard: false });
    elementoModal.addEventListener('hidden.bs.modal', limpiarFormularioCompra);
}

/**
 * Recarga el listado al cambiar un filtro. El buscador aplica un debounce de 500 ms. Tom Select
 * emite el evento 'change' sobre el <select> original.
 */
function configurarListenersFiltros() {
    const recargar = () => cargarPaginaCompras(0);

    document.querySelectorAll('#filtro-anio, #filtro-proveedor, #filtro-mes, #filtro-metodo, #filtro-forma, #filtro-estatus')
        .forEach(select => select.addEventListener('change', recargar));

    document.getElementById('input-busqueda-compras').addEventListener('input', Utils.debounce(recargar, 500));
}

/** Enlaza los botones de la pantalla: nueva compra, encabezados ordenables, pie del modal y archivos. */
function configurarBotonesCompra() {
    document.getElementById('btn-nueva-compra').addEventListener('click', abrirModalNuevaCompra);

    document.querySelectorAll('[data-columna-orden]').forEach(encabezado => {
        encabezado.addEventListener('click', () => aplicarOrdenamiento(encabezado.dataset.columnaOrden));
    });

    document.getElementById('btn-cmp-eliminar').addEventListener('click', confirmarInactivacionCompra);
    document.getElementById('btn-cmp-cancelar').addEventListener('click', cancelarEdicionCompra);
    document.getElementById('btn-cmp-editar').addEventListener('click', () => configurarUICompra('editar'));
    document.getElementById('btn-cmp-guardar').addEventListener('click', guardarCompra);

    ['pdf', 'xml'].forEach(tipo => {
        document.getElementById(`btn-adjuntar-${tipo}`).addEventListener('click', () => adjuntarArchivo(tipo));
        document.getElementById(`btn-eliminar-${tipo}`).addEventListener('click', () => eliminarArchivoSeleccionado(tipo));
        document.getElementById(`btn-descarga-${tipo}`).addEventListener('click', () => descargarArchivo(tipo));
        document.getElementById(`cmp-file-${tipo}`).addEventListener('change', (evento) => manejarSeleccionArchivo(tipo, evento.target));
    });
}

/** Enlaza los campos del formulario que disparan reglas en tiempo real. */
function configurarListenersFormularioCompra() {
    document.getElementById('cmp-metodo').addEventListener('change', evaluarReglasCondicionales);
    document.getElementById('cmp-estatus').addEventListener('change', evaluarReglasCondicionales);
    document.getElementById('cmp-subtotal').addEventListener('input', calcularFinanzas);
    document.getElementById('cmp-iva').addEventListener('change', calcularFinanzas);
    document.getElementById('cmp-fecha-emision').addEventListener('change', actualizarLimitesDeFechas);
    document.getElementById('cmp-proveedor').addEventListener('change', autocompletarRfcDelProveedor);
}

// ==========================================
// 3. COMBOBOX DE PROVEEDORES
// ==========================================

/*
 * Opciones del selector de proveedor según el contexto:
 *
 *   Contexto             Proveedores
 *   -------------------  ----------------------------------------------------------
 *   Filtro del catálogo  Activos e inactivos con al menos una compra activa.
 *   Alta                 Solo activos.
 *   Detalle              El proveedor de la compra, activo o inactivo.
 *   Edición              Activos y el proveedor original, aunque esté inactivo.
 *
 * El backend aplica la misma regla al guardar. Las opciones del formulario se reconstruyen en cada
 * apertura para no arrastrar datos de otra compra.
 */

/** Convierte un proveedor del backend ({id, nombre, rfc}) en una opción de Tom Select. */
function aOpcionSelectorProveedor(proveedor) {
    return { value: String(proveedor.id), text: proveedor.nombre, rfc: proveedor.rfc };
}

/**
 * Crea o recrea un selector con búsqueda por nombre y RFC. El <select> original conserva el id
 * del proveedor como valor.
 *
 * @param {HTMLSelectElement} selectElement - Elemento a transformar.
 * @param {TomSelect|null} instanciaPrevia - Instancia anterior que debe destruirse.
 * @param {Array} proveedores - Proveedores ({id, nombre, rfc}).
 * @param {boolean} incluirOpcionTodos - Agrega la opción "TODOS" para el filtro.
 */
function crearSelectorProveedor(selectElement, instanciaPrevia, proveedores, incluirOpcionTodos) {
    if (instanciaPrevia) {
        instanciaPrevia.destroy();
    }

    const opciones = proveedores.map(aOpcionSelectorProveedor);

    if (incluirOpcionTodos) {
        opciones.unshift({ value: '', text: 'TODOS', rfc: '' });
    }

    return new TomSelect(selectElement, {
        options: opciones,
        valueField: 'value',
        labelField: 'text',
        searchField: ['text', 'rfc'],
        maxItems: 1,
        placeholder: incluirOpcionTodos ? 'TODOS' : 'Seleccione un proveedor...',
        allowEmptyOption: incluirOpcionTodos,
        render: {
            // "escape" evita que el contenido de un proveedor se interprete como HTML.
            option: (data, escape) => `
                <div>
                    <span>${escape(data.text)}</span>
                    ${data.rfc ? `<br><small class="text-muted">${escape(data.rfc)}</small>` : ''}
                </div>
            `,
            item: (data, escape) => `<div>${escape(data.text)}</div>`
        }
    });
}

/**
 * Reconstruye el selector del formulario. Al ver o editar, agrega el proveedor original si está
 * inactivo, sin duplicarlo.
 *
 * La selección se limpia antes que las opciones porque Tom Select conserva las seleccionadas.
 *
 * @param {{id: number, nombre: string, rfc: string}|null} proveedorOriginal - Proveedor de la compra, o null al crear.
 */
function cargarOpcionesProveedorFormulario(proveedorOriginal) {
    const opciones = proveedoresActivosParaFormulario.map(aOpcionSelectorProveedor);

    if (proveedorOriginal) {
        const opcionOriginal = aOpcionSelectorProveedor(proveedorOriginal);
        const yaEstaEnLaLista = opciones.some(opcion => opcion.value === opcionOriginal.value);

        if (!yaEstaEnLaLista) {
            opciones.push(opcionOriginal);
            opciones.sort((a, b) => a.text.localeCompare(b.text, 'es'));
        }
    }

    tomSelectCompraProveedor.clear();
    tomSelectCompraProveedor.clearOptions();
    opciones.forEach(opcion => tomSelectCompraProveedor.addOption(opcion));
    tomSelectCompraProveedor.refreshOptions(false);
}

/**
 * Completa el RFC del emisor con el del proveedor elegido; el usuario puede modificarlo. En modo
 * detalle se respeta el RFC registrado.
 */
function autocompletarRfcDelProveedor(evento) {
    if (modoCompraActual === 'detalle') return;

    const opcionElegida = tomSelectCompraProveedor.options[evento.target.value];
    if (opcionElegida && opcionElegida.rfc) {
        document.getElementById('cmp-rfc-emisor').value = opcionElegida.rfc;
    }
}

// ==========================================
// 4. LISTADO: FILTROS, ORDENAMIENTO Y TABLA
// ==========================================

/** Pinta la flecha de cada columna ordenable: dirección (arriba = desc, abajo = asc) y si está encendida. */
function actualizarIconosOrdenamiento() {
    Object.keys(ordenamiento).forEach(columna => {
        const icono = document.getElementById(`icono-orden-${columna}`);
        if (!icono) return;

        const { direccion, activa } = ordenamiento[columna];
        const claseFlecha = direccion === 'desc' ? 'bi-arrow-up' : 'bi-arrow-down';
        const claseEncendido = activa ? 'text-white' : 'text-white-50';
        icono.className = `bi ${claseFlecha} ${claseEncendido}`;
    });
}

/**
 * Ordena por fecha de emisión o total. Si la columna está activa invierte la dirección; si no,
 * la activa con su última dirección. Regresa a la primera página.
 */
function aplicarOrdenamiento(columna) {
    const otraColumna = columna === 'fechaEmision' ? 'total' : 'fechaEmision';

    if (ordenamiento[columna].activa) {
        ordenamiento[columna].direccion = ordenamiento[columna].direccion === 'asc' ? 'desc' : 'asc';
    } else {
        ordenamiento[columna].activa = true;
        ordenamiento[otraColumna].activa = false;
    }

    actualizarIconosOrdenamiento();
    cargarPaginaCompras(0);
}

/**
 * Carga una página con los filtros y el orden elegidos. El servidor resuelve filtrado, orden y
 * paginación; los filtros nulos se ignoran.
 *
 * @param {number} pagina - Número de página, desde 0.
 */
async function cargarPaginaCompras(pagina) {
    mostrarMensajeEnTablaCompras('Cargando compras...', 'text-muted py-4', true);

    const filtros = {
        texto: document.getElementById('input-busqueda-compras').value.trim(),
        anio: document.getElementById('filtro-anio').value,
        proveedorId: document.getElementById('filtro-proveedor').value || null,
        mes: document.getElementById('filtro-mes').value || null,
        metodoPago: document.getElementById('filtro-metodo').value || null,
        formaPago: document.getElementById('filtro-forma').value || null,
        estatus: document.getElementById('filtro-estatus').value || null
    };

    const columnaActiva = ordenamiento.fechaEmision.activa ? 'fechaEmision' : 'total';
    const direccion = ordenamiento[columnaActiva].direccion;
    const propiedad = MAPA_RUTA_ORDENAMIENTO[columnaActiva];

    try {
        const respuesta = await api.post(`/compras/buscar?page=${pagina}&size=50&sort=${propiedad},${direccion}`, filtros);

        renderizarTablaCompras(respuesta.content);
        Utils.renderizarPaginacion(respuesta, 'paginacion-compras', 'info-paginacion-compras', cargarPaginaCompras);

    } catch (error) {
        mostrarMensajeEnTablaCompras('Error al cargar los datos. Intente nuevamente.', 'text-danger py-4', false);
    }
}

/** Reemplaza el contenido de la tabla por una sola fila con un mensaje (cargando, error o sin resultados). */
function mostrarMensajeEnTablaCompras(mensaje, clases, conSpinner) {
    const cuerpoTabla = document.getElementById('tbody-compras');
    cuerpoTabla.innerHTML = '';

    const fila = document.createElement('tr');
    const celda = document.createElement('td');
    celda.colSpan = 8;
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

/** Dibuja las filas del catálogo, o un aviso si no hay resultados. */
function renderizarTablaCompras(compras) {
    if (!compras || compras.length === 0) {
        mostrarMensajeEnTablaCompras('No se encontraron Compras', 'text-muted py-4 fw-bold', false);
        return;
    }

    const cuerpoTabla = document.getElementById('tbody-compras');
    cuerpoTabla.innerHTML = '';
    compras.forEach(compra => cuerpoTabla.appendChild(crearFilaCompra(compra)));
}

/** Crea una celda de tabla con texto. Se usa textContent para que ningún dato se interprete como HTML. */
function crearCeldaCompra(texto, clases = '') {
    const celda = document.createElement('td');
    celda.className = clases;
    celda.textContent = texto;
    return celda;
}

/**
 * Construye la fila de una compra. Los datos se asignan con textContent para que no se
 * interpreten como HTML.
 */
function crearFilaCompra(compra) {
    const pago = compra.detallePago;
    const estilo = ESTILOS_ESTATUS[compra.estatus] || { color: '', esquina: '' };

    const fila = document.createElement('tr');
    fila.style.cursor = 'pointer';
    fila.addEventListener('click', () => abrirDetalleCompra(compra.id));

    const celdaProveedor = crearCeldaCompra(compra.proveedorNombre, 'text-start text-truncate');
    celdaProveedor.style.maxWidth = '200px';
    celdaProveedor.title = compra.proveedorNombre;

    const celdaEstatus = crearCeldaCompra(compra.estatus, `celda-estatus ${estilo.color} position-relative`);
    const esquinaEstatus = document.createElement('div');
    esquinaEstatus.className = `esquina-estatus ${estilo.esquina}`;
    celdaEstatus.appendChild(esquinaEstatus);

    // Los días corrientes solo aplican a compras pendientes.
    const celdaDias = crearCeldaCompra('', 'text-center');
    if (compra.estatus === 'PENDIENTE') {
        celdaDias.appendChild(crearIndicadorDiasCorrientes(compra.fechaEmision, pago.fechaLimite));
    } else {
        celdaDias.textContent = '-';
    }

    // En PUE no hay plazo de crédito, por lo que se muestra N/A.
    const celdaLimite = crearCeldaCompra('');
    if (pago.metodoPago === 'PUE') {
        const textoNoAplica = document.createElement('span');
        textoNoAplica.className = 'text-muted';
        textoNoAplica.textContent = 'N/A';
        celdaLimite.appendChild(textoNoAplica);
    } else {
        celdaLimite.textContent = Utils.formatearFechaCorta(pago.fechaLimite);
    }

    fila.append(
        crearCeldaCompra(Utils.formatearFechaCorta(compra.fechaEmision)),
        crearCeldaCompra(compra.folio),
        celdaProveedor,
        crearCeldaCompra(Utils.catalogoMetodoPago[pago.metodoPago] || pago.metodoPago),
        crearCeldaCompra(Utils.formatearMoneda(compra.detalleFinanciero.total), 'text-end text-dark'),
        celdaEstatus,
        celdaDias,
        celdaLimite
    );

    return fila;
}

/**
 * Indicador de días transcurridos desde la emisión. Marca la compra como vencida solo después
 * de la fecha límite.
 *
 * @param {string} claseNormal - Clases CSS cuando no está vencida.
 */
function crearIndicadorDiasCorrientes(fechaEmision, fechaLimite, claseNormal = '') {
    const { dias, vencida } = Utils.calcularDiasCorrientes(fechaEmision, fechaLimite);

    const indicador = document.createElement('span');
    if (vencida) {
        indicador.className = 'text-danger fw-bold';
        indicador.textContent = Utils.formatearDiasVencida(dias);
    } else {
        indicador.className = claseNormal;
        indicador.textContent = dias;
    }
    return indicador;
}

// ==========================================
// 5. MODAL: MODOS Y REGLAS CONDICIONALES
// ==========================================

/**
 * Configura título, edición de campos, botones y controles especiales según el modo
 * ('crear', 'detalle' o 'editar').
 */
function configurarUICompra(modo) {
    modoCompraActual = modo;
    const configuracion = MODOS_COMPRA[modo];

    document.getElementById('modal-compra-title').textContent = configuracion.titulo;

    aplicarSoloLecturaFormularioCompra(configuracion.soloLectura);
    configurarInputSubtotal(modo);

    BOTONES_MODAL_COMPRA.forEach(idBoton => {
        const debeVerse = configuracion.botones.includes(idBoton);
        document.getElementById(idBoton).classList.toggle('d-none', !debeVerse);
    });

    // Los Días Corrientes solo se muestran en el detalle de una compra PENDIENTE.
    const esDetalleDePendiente = modo === 'detalle' && document.getElementById('cmp-estatus').value === 'PENDIENTE';
    document.getElementById('container-dias-corrientes').classList.toggle('d-none', !esDetalleDePendiente);

    if (!configuracion.soloLectura) {
        evaluarReglasCondicionales();
    }

    // Los botones de archivos dependen del modo y de si hay archivo, así que se recalculan siempre.
    actualizarUIArchivo('pdf');
    actualizarUIArchivo('xml');
}

/**
 * Bloquea o habilita los campos. Monto IVA y total siempre son de solo lectura; la marca de
 * obligatorio solo se muestra al editar.
 */
function aplicarSoloLecturaFormularioCompra(soloLectura) {
    document.querySelectorAll(
        '#form-compra input[type="text"]:not(#cmp-monto-iva, #cmp-total), ' +
        '#form-compra input[type="date"], #form-compra input[type="number"], #form-compra textarea'
    ).forEach(campo => { campo.readOnly = soloLectura; });

    document.querySelectorAll('#form-compra select').forEach(select => { select.disabled = soloLectura; });

    if (soloLectura) {
        tomSelectCompraProveedor.disable();
    } else {
        tomSelectCompraProveedor.enable();
    }

    document.querySelectorAll('#form-compra .label-req').forEach(etiqueta => {
        etiqueta.classList.toggle('required-field', !soloLectura);
    });
}

/**
 * En detalle el subtotal se muestra con formato de moneda; al editar se restaura el valor
 * numérico original.
 */
function configurarInputSubtotal(modo) {
    if (modo === 'detalle') return;

    const inputSubtotal = document.getElementById('cmp-subtotal');
    inputSubtotal.type = 'number';

    if (modo === 'crear') {
        delete inputSubtotal.dataset.valorCrudo;
    } else if (inputSubtotal.dataset.valorCrudo !== undefined) {
        inputSubtotal.value = inputSubtotal.dataset.valorCrudo;
    }
}

/**
 * Aplica las dependencias entre campos que se evalúan cada vez que cambia el Método de Pago o
 * el Estatus: Fecha Límite y Fecha de Pago. En modo detalle no hace nada.
 */
function evaluarReglasCondicionales() {
    if (modoCompraActual === 'detalle') return;

    aplicarReglaFechaLimite(document.getElementById('cmp-metodo').value);
    aplicarReglaFechaPago(document.getElementById('cmp-estatus').value);
    actualizarLimitesDeFechas();
}

/**
 * En PUE la fecha límite la asigna el sistema y el campo se bloquea; en PPD es obligatoria.
 */
function aplicarReglaFechaLimite(metodoPago) {
    const inputFechaLimite = document.getElementById('cmp-fecha-limite');
    const etiquetaFechaLimite = document.getElementById('label-cmp-fecha-limite');

    if (metodoPago === 'PUE') {
        inputFechaLimite.type = 'text';
        inputFechaLimite.value = 'N/A';
        inputFechaLimite.readOnly = true;
        etiquetaFechaLimite.classList.remove('label-req', 'required-field');
    } else if (metodoPago === 'PPD') {
        inputFechaLimite.type = 'date';
        inputFechaLimite.readOnly = false;
        if (inputFechaLimite.value === 'N/A') inputFechaLimite.value = '';
        etiquetaFechaLimite.classList.add('label-req', 'required-field');
    }
}

/**
 * La fecha de pago solo se captura para compras pagadas; en otro estatus el campo se bloquea.
 */
function aplicarReglaFechaPago(estatus) {
    const inputFechaPago = document.getElementById('cmp-fecha-pago');
    const etiquetaFechaPago = document.getElementById('label-cmp-fecha-pago');

    if (estatus === 'PAGADA') {
        inputFechaPago.type = 'date';
        inputFechaPago.readOnly = false;
        if (inputFechaPago.value === 'PENDIENTE' || inputFechaPago.value === 'CANCELADA') inputFechaPago.value = '';
        etiquetaFechaPago.classList.add('label-req', 'required-field');
    } else if (estatus === 'PENDIENTE' || estatus === 'CANCELADA') {
        inputFechaPago.type = 'text';
        inputFechaPago.value = estatus;
        inputFechaPago.readOnly = true;
        etiquetaFechaPago.classList.remove('label-req', 'required-field');
    }
}

/**
 * Restringe los selectores de fecha: límite y pago no anteriores a la emisión, y pago no
 * posterior a hoy. La validación definitiva ocurre al guardar.
 */
function actualizarLimitesDeFechas() {
    const fechaEmision = document.getElementById('cmp-fecha-emision').value;
    const inputFechaLimite = document.getElementById('cmp-fecha-limite');
    const inputFechaPago = document.getElementById('cmp-fecha-pago');

    inputFechaLimite.min = fechaEmision;
    inputFechaPago.min = fechaEmision;
    inputFechaPago.max = Utils.hoyLocalISO();
}

/**
 * Vista previa de IVA y total durante la captura. Los importes definitivos los calcula el
 * servidor.
 */
function calcularFinanzas() {
    const subtotal = parseFloat(document.getElementById('cmp-subtotal').value) || 0;
    const ivaSeleccionado = document.getElementById('cmp-iva').value;

    // Con "Seleccione..." todavía no hay porcentaje elegido.
    if (!ivaSeleccionado) {
        document.getElementById('cmp-monto-iva').value = Utils.formatearMoneda(0);
        document.getElementById('cmp-total').value = Utils.formatearMoneda(0);
        return;
    }

    const porcentaje = ivaSeleccionado === 'EXENTO' ? 0 : parseFloat(ivaSeleccionado);
    const montoIva = subtotal * (porcentaje / 100);

    document.getElementById('cmp-monto-iva').value = Utils.formatearMoneda(montoIva);
    document.getElementById('cmp-total').value = Utils.formatearMoneda(subtotal + montoIva);
}

/**
 * Restaura los campos de fecha, que las reglas condicionales pueden convertir en texto, para que
 * el cambio no persista en la siguiente compra.
 */
function restaurarCamposDeFecha() {
    document.getElementById('cmp-fecha-limite').type = 'date';
    document.getElementById('cmp-fecha-pago').type = 'date';
}

/**
 * Restablece el formulario, los archivos seleccionados y las marcas de obligatorio. Los campos
 * ocultos se limpian aparte porque reset() no los restaura.
 */
function limpiarFormularioCompra() {
    document.getElementById('form-compra').reset();
    document.getElementById('cmp-id').value = '';
    document.getElementById('cmp-version').value = '';
    document.getElementById('cmp-file-pdf').value = '';
    document.getElementById('cmp-file-xml').value = '';

    restaurarCamposDeFecha();
    document.getElementById('label-cmp-fecha-limite').classList.remove('label-req', 'required-field');
    document.getElementById('label-cmp-fecha-pago').classList.remove('label-req', 'required-field');
}

// ==========================================
// 6. DETALLE Y ALTA
// ==========================================

/** Abre el formulario de alta, que solo ofrece proveedores activos. */
function abrirModalNuevaCompra() {
    limpiarFormularioCompra();
    cargarOpcionesProveedorFormulario(null);
    estadoArchivos = estadoArchivosVacio();

    configurarUICompra('crear');
    modalCompraInstancia.show();
}

/**
 * Muestra una compra consultándola en el servidor para obtener su versión vigente. También se
 * usa para descartar una edición.
 */
async function abrirDetalleCompra(id) {
    try {
        const compra = await api.get(`/compras/${id}`);

        cargarCompraEnFormulario(compra);
        configurarUICompra('detalle');
        mostrarValoresDeDetalle(compra);

        modalCompraInstancia.show();
    } catch (error) {
        console.error('Error al cargar detalle de compra', error);
    }
}

/** Copia los datos de la compra a los campos del formulario y reconstruye el combobox de proveedor. */
function cargarCompraEnFormulario(compra) {
    restaurarCamposDeFecha();

    // El proveedor original se conserva aunque esté inactivo y se selecciona en modo "silent" para
    // no sobrescribir el RFC registrado en la compra.
    cargarOpcionesProveedorFormulario({ id: compra.proveedorId, nombre: compra.proveedorNombre, rfc: compra.rfcEmisor });
    tomSelectCompraProveedor.setValue(String(compra.proveedorId), true);

    document.getElementById('cmp-id').value = compra.id;
    document.getElementById('cmp-version').value = compra.version;
    document.getElementById('cmp-folio').value = compra.folio;
    document.getElementById('cmp-rfc-emisor').value = compra.rfcEmisor;
    document.getElementById('cmp-fecha-emision').value = compra.fechaEmision;
    document.getElementById('cmp-estatus').value = compra.estatus;
    document.getElementById('cmp-observaciones').value = compra.observaciones || '';

    document.getElementById('cmp-metodo').value = compra.detallePago.metodoPago;
    document.getElementById('cmp-forma-pago').value = compra.detallePago.formaPago;
    document.getElementById('cmp-fecha-limite').value = compra.detallePago.fechaLimite || '';
    document.getElementById('cmp-fecha-pago').value = compra.detallePago.fechaPago || '';

    document.getElementById('cmp-subtotal').value = compra.detalleFinanciero.subtotal;
    document.getElementById('cmp-iva').value = compra.detalleFinanciero.ivaExento ? 'EXENTO' : compra.detalleFinanciero.porcentajeIva;
    calcularFinanzas();

    document.getElementById('cmp-dias-corrientes').replaceChildren(
        crearIndicadorDiasCorrientes(compra.fechaEmision, compra.detallePago.fechaLimite, 'text-dark fw-bold')
    );

    // Solo se refleja si hay archivos en el servidor, no su nombre físico.
    estadoArchivos = {
        pdf: { existeEnBackend: !!compra.rutaPdf, archivoNuevo: null, marcadoParaEliminar: false },
        xml: { existeEnBackend: !!compra.rutaXml, archivoNuevo: null, marcadoParaEliminar: false }
    };
    document.getElementById('cmp-file-pdf').value = '';
    document.getElementById('cmp-file-xml').value = '';
}

/**
 * Adapta los valores que se presentan en detalle: "N/A" para la fecha límite en PUE, el estatus
 * en lugar de la fecha de pago cuando no se ha pagado, y el subtotal con formato de moneda.
 */
function mostrarValoresDeDetalle(compra) {
    if (compra.detallePago.metodoPago === 'PUE') {
        const inputFechaLimite = document.getElementById('cmp-fecha-limite');
        inputFechaLimite.type = 'text';
        inputFechaLimite.value = 'N/A';
    }

    if (compra.estatus === 'PENDIENTE' || compra.estatus === 'CANCELADA') {
        const inputFechaPago = document.getElementById('cmp-fecha-pago');
        inputFechaPago.type = 'text';
        inputFechaPago.value = compra.estatus;
    }

    const inputSubtotal = document.getElementById('cmp-subtotal');
    inputSubtotal.dataset.valorCrudo = compra.detalleFinanciero.subtotal;
    inputSubtotal.type = 'text';
    inputSubtotal.value = Utils.formatearMoneda(compra.detalleFinanciero.subtotal);
}

/** Sale del modo edición descartando los cambios: vuelve a cargar el detalle con los datos del servidor. */
function cancelarEdicionCompra() {
    const id = document.getElementById('cmp-id').value;
    abrirDetalleCompra(id);
}

// ==========================================
// 7. VALIDACIONES EN PANTALLA
// ==========================================

/*
 * Validaciones previas al envío. Cada función muestra el primer problema y devuelve false.
 *
 * Las fechas se comparan como texto "YYYY-MM-DD", cuyo orden coincide con el cronológico y evita
 * efectos de zona horaria.
 */

/** Muestra una alerta de validación y devuelve false, para escribir "return rechazarCaptura(...)". */
function rechazarCaptura(titulo, mensaje) {
    Utils.mostrarAlerta(titulo, mensaje);
    return false;
}

/**
 * Lee y normaliza el formulario. Descarta los textos de presentación de las fechas y solo
 * conserva la fecha límite en PPD y la de pago en compras pagadas.
 */
function leerFormularioCompra() {
    const id = document.getElementById('cmp-id').value;
    const metodoPago = document.getElementById('cmp-metodo').value;
    const estatus = document.getElementById('cmp-estatus').value;

    let fechaLimite = document.getElementById('cmp-fecha-limite').value;
    if (metodoPago === 'PUE' || fechaLimite === 'N/A' || fechaLimite === '') fechaLimite = null;

    let fechaPago = document.getElementById('cmp-fecha-pago').value;
    if (estatus !== 'PAGADA' || fechaPago === 'PENDIENTE' || fechaPago === 'CANCELADA' || fechaPago === '') fechaPago = null;

    return {
        id,
        // Al crear se envía 0; al editar, la versión consultada por el usuario.
        version: id ? parseInt(document.getElementById('cmp-version').value, 10) : 0,
        proveedorId: document.getElementById('cmp-proveedor').value,
        folio: document.getElementById('cmp-folio').value.trim(),
        rfcEmisor: document.getElementById('cmp-rfc-emisor').value.trim().toUpperCase(),
        fechaEmision: document.getElementById('cmp-fecha-emision').value,
        metodoPago,
        estatus,
        formaPago: document.getElementById('cmp-forma-pago').value,
        subtotal: document.getElementById('cmp-subtotal').value.trim(),
        iva: document.getElementById('cmp-iva').value,
        fechaLimite,
        fechaPago,
        observaciones: document.getElementById('cmp-observaciones').value.trim() || null
    };
}

/**
 * Ejecuta las validaciones en orden y se detiene en la primera que falla.
 *
 * @returns {boolean} true si la compra puede enviarse.
 */
function validarCompra(datos) {
    return validarCamposObligatorios(datos)
        && validarRfcEmisor(datos.rfcEmisor)
        && validarMontosCompra(datos.subtotal, datos.iva)
        && validarFechaLimite(datos)
        && validarFechaPago(datos);
}

/**
 * Campos obligatorios de la compra; "Exento" cuenta como selección de IVA.
 */
function validarCamposObligatorios(datos) {
    const hayCamposVacios = !datos.proveedorId || !datos.folio || !datos.rfcEmisor || !datos.fechaEmision
        || !datos.metodoPago || !datos.estatus || !datos.formaPago || !datos.subtotal || !datos.iva;

    if (hayCamposVacios) {
        return rechazarCaptura('Campos Incompletos', 'Llene todos los campos obligatorios marcados con asterisco rojo.');
    }
    return true;
}

/** El RFC del emisor debe tener 12 o 13 caracteres. */
function validarRfcEmisor(rfcEmisor) {
    if (rfcEmisor.length < 12 || rfcEmisor.length > 13) {
        return rechazarCaptura('Longitud inválida', 'El RFC del Emisor debe tener entre 12 y 13 caracteres.');
    }
    return true;
}

/**
 * Valida que el subtotal sea positivo y que subtotal y total respeten 13 enteros y 2 decimales.
 * Los decimales se revisan sobre el texto capturado, antes de la conversión numérica. El cálculo del
 * total es aproximado; el servidor realiza el definitivo.
 *
 * @param {string} subtotalTexto - Texto del campo Subtotal.
 * @param {string} ivaSeleccionado - '16', '8', '0' o 'EXENTO'.
 */
function validarMontosCompra(subtotalTexto, ivaSeleccionado) {
    const subtotal = Number(subtotalTexto);

    if (!(subtotal > 0)) {
        return rechazarCaptura('Monto inválido', 'El Subtotal debe ser mayor a 0.');
    }

    const [parteEntera, parteDecimal = ''] = subtotalTexto.split('.');
    const soloDigitos = /^\d*$/.test(parteEntera) && /^\d*$/.test(parteDecimal);
    const digitosEnteros = parteEntera.replace(/^0+/, '').length;

    if (!soloDigitos || digitosEnteros > 13 || parteDecimal.length > 2) {
        return rechazarCaptura('Monto inválido', 'El Subtotal admite máximo 13 enteros y 2 decimales (por ejemplo 1250.50).');
    }

    const porcentaje = ivaSeleccionado === 'EXENTO' ? 0 : parseFloat(ivaSeleccionado);
    const total = subtotal * (1 + porcentaje / 100);

    if (total > MONTO_MAXIMO_COMPRA) {
        return rechazarCaptura('Monto inválido', 'El Total (Subtotal más IVA) excede el máximo permitido de 13 enteros y 2 decimales. Reduzca el Subtotal.');
    }
    return true;
}

/**
 * En PPD la fecha límite es obligatoria y no puede ser anterior a la emisión, aunque puede ser el
 * mismo día.
 */
function validarFechaLimite(datos) {
    if (datos.metodoPago !== 'PPD') {
        return true;
    }
    if (!datos.fechaLimite) {
        return rechazarCaptura('Regla de Negocio', 'Si el método es PPD, la Fecha Límite es obligatoria.');
    }
    if (datos.fechaLimite < datos.fechaEmision) {
        return rechazarCaptura('Regla de Negocio', 'La Fecha Límite no puede ser anterior a la Fecha de Emisión.');
    }
    return true;
}

/**
 * Una compra pagada requiere fecha de pago entre la fecha de emisión y hoy.
 */
function validarFechaPago(datos) {
    if (datos.estatus !== 'PAGADA') {
        return true;
    }
    if (!datos.fechaPago) {
        return rechazarCaptura('Regla de Negocio', 'Si el estatus es PAGADA, la Fecha de Pago es obligatoria.');
    }
    if (datos.fechaPago < datos.fechaEmision) {
        return rechazarCaptura('Regla de Negocio', 'La Fecha de Pago no puede ser anterior a la Fecha de Emisión.');
    }
    if (datos.fechaPago > Utils.hoyLocalISO()) {
        return rechazarCaptura('Regla de Negocio', 'La Fecha de Pago no puede ser posterior a la fecha actual.');
    }
    return true;
}

// ==========================================
// 8. GUARDAR Y ELIMINAR
// ==========================================

/** Construye el cuerpo que espera CompraDTO. */
function construirCompraDTO(datos) {
    return {
        proveedorId: parseInt(datos.proveedorId, 10),
        folio: datos.folio,
        rfcEmisor: datos.rfcEmisor,
        fechaEmision: datos.fechaEmision,
        estatus: datos.estatus,
        observaciones: datos.observaciones,
        version: datos.version,

        // Solo tienen efecto al editar y solo si no se adjunta un archivo nuevo del mismo tipo.
        eliminarPdf: estadoArchivos.pdf.marcadoParaEliminar,
        eliminarXml: estadoArchivos.xml.marcadoParaEliminar,

        detallePago: {
            metodoPago: datos.metodoPago,
            formaPago: datos.formaPago,
            fechaLimite: datos.fechaLimite,
            fechaPago: datos.fechaPago
        },

        // Monto IVA y total no se envían: los calcula el servidor.
        detalleFinanciero: {
            subtotal: parseFloat(datos.subtotal),
            porcentajeIva: datos.iva === 'EXENTO' ? 0 : parseFloat(datos.iva),
            ivaExento: datos.iva === 'EXENTO'
        }
    };
}

/**
 * Arma el multipart con el JSON en "datos" y los archivos nuevos en "pdf" y "xml".
 */
function construirFormDataCompra(compraDTO) {
    const formData = new FormData();
    formData.append('datos', new Blob([JSON.stringify(compraDTO)], { type: 'application/json' }));

    if (estadoArchivos.pdf.archivoNuevo) formData.append('pdf', estadoArchivos.pdf.archivoNuevo);
    if (estadoArchivos.xml.archivoNuevo) formData.append('xml', estadoArchivos.xml.archivoNuevo);

    return formData;
}

/**
 * Valida y guarda la compra según el modo del modal. Si tiene éxito, cierra el modal y recarga
 * el listado.
 */
async function guardarCompra() {
    const datos = leerFormularioCompra();

    if (!validarCompra(datos)) {
        return;
    }

    const formData = construirFormDataCompra(construirCompraDTO(datos));

    try {
        if (modoCompraActual === 'editar') {
            await api.put(`/compras/${datos.id}`, formData, true);
            Utils.mostrarAlerta('Actualizada', 'Compra editada correctamente.', 'success', 1500);
        } else {
            await api.post('/compras', formData, true);
            Utils.mostrarAlerta('Registrada', 'Compra dada de alta.', 'success', 1500);
        }

        modalCompraInstancia.hide();
        cargarPaginaCompras(0);

    } catch (error) {
        manejarErrorAlGuardarCompra(error);
    }
}

/**
 * Ante un conflicto de concurrencia al editar, cierra el modal y recarga porque los datos están
 * desactualizados. En otros errores conserva lo capturado para corregir y reintentar.
 */
function manejarErrorAlGuardarCompra(error) {
    const hayConflictoDeConcurrencia = error.status === 409 && modoCompraActual === 'editar';

    if (hayConflictoDeConcurrencia) {
        modalCompraInstancia.hide();
        cargarPaginaCompras(0);
    }
}

/**
 * Solicita confirmación y aplica la baja lógica: la compra deja de aparecer en listados y
 * reportes, sin cambiar su estatus.
 */
async function confirmarInactivacionCompra() {
    const id = document.getElementById('cmp-id').value;
    const folio = document.getElementById('cmp-folio').value;

    const confirmacion = await Utils.confirmarAccion({
        titulo: '¿Inactivar Compra?',
        texto: `La compra con folio "${folio}" será inactivada y dejará de aparecer en el catálogo y los reportes.`,
        colorConfirmar: '#dc3545',
        colorCancelar: '#212529',
        textoConfirmar: 'Sí, inactivar'
    });

    if (!confirmacion.isConfirmed) {
        return;
    }

    try {
        await api.delete(`/compras/${id}`);
        Utils.mostrarAlerta('Inactivada', 'Compra inactivada exitosamente.', 'success', 1500);
        modalCompraInstancia.hide();
        cargarPaginaCompras(0);
    } catch (error) {
        // api.js ya mostró el mensaje de error al usuario.
    }
}

// ==========================================
// 9. ARCHIVOS ADJUNTOS PDF / XML
// ==========================================

/** Descarga el adjunto con el navegador; el servidor define el nombre del archivo. */
function descargarArchivo(tipo) {
    const id = document.getElementById('cmp-id').value;
    window.open(`/api/compras/${id}/archivos/${tipo}`, '_blank');
}

/** Botón "Adjuntar": abre el explorador de archivos (el input de archivo está oculto). */
function adjuntarArchivo(tipo) {
    document.getElementById(`cmp-file-${tipo}`).click();
}

/** Registra el archivo elegido. La extensión se valida en el servidor. */
function manejarSeleccionArchivo(tipo, input) {
    const archivo = input.files[0];
    if (!archivo) return;

    estadoArchivos[tipo].archivoNuevo = archivo;
    estadoArchivos[tipo].marcadoParaEliminar = false;

    actualizarUIArchivo(tipo);
    Utils.mostrarAlerta('Archivo cargado', `El archivo ${tipo.toUpperCase()} se adjuntó correctamente.`, 'success', 1200);
}

/**
 * Tras confirmar, descarta un archivo aún no enviado o marca el existente para eliminarlo al
 * guardar.
 */
async function eliminarArchivoSeleccionado(tipo) {
    const habiaSeleccionNueva = !!estadoArchivos[tipo].archivoNuevo;

    const confirmacion = await Utils.confirmarAccion({
        titulo: `¿Eliminar ${tipo.toUpperCase()}?`,
        texto: habiaSeleccionNueva
            ? `Se descartará el archivo ${tipo.toUpperCase()} seleccionado.`
            : `Se eliminará el archivo ${tipo.toUpperCase()} asociado a esta compra.`,
        colorConfirmar: '#dc3545',
        textoConfirmar: 'Sí, eliminar'
    });

    if (!confirmacion.isConfirmed) return;

    if (habiaSeleccionNueva) {
        estadoArchivos[tipo].archivoNuevo = null;
        document.getElementById(`cmp-file-${tipo}`).value = '';
    } else if (estadoArchivos[tipo].existeEnBackend) {
        estadoArchivos[tipo].marcadoParaEliminar = true;
    }

    actualizarUIArchivo(tipo);
    Utils.mostrarAlerta('Archivo eliminado', `El archivo ${tipo.toUpperCase()} fue eliminado.`, 'success', 1200);
}

/**
 * Actualiza los botones según el modo y la existencia del archivo: adjuntar o eliminar al
 * editar, y descargar en detalle.
 */
function actualizarUIArchivo(tipo) {
    const estado = estadoArchivos[tipo];
    const grupoEditable = document.getElementById(`grupo-editable-${tipo}`);
    const botonAdjuntar = document.getElementById(`btn-adjuntar-${tipo}`);
    const botonEliminar = document.getElementById(`btn-eliminar-${tipo}`);
    const botonDescarga = document.getElementById(`btn-descarga-${tipo}`);

    const tieneArchivo = !!estado.archivoNuevo || (estado.existeEnBackend && !estado.marcadoParaEliminar);

    if (modoCompraActual === 'detalle') {
        grupoEditable.classList.add('d-none');
        botonDescarga.classList.remove('d-none');
        botonDescarga.disabled = !tieneArchivo;
        botonDescarga.textContent = tieneArchivo ? `Descargar ${tipo.toUpperCase()}` : `Sin ${tipo.toUpperCase()} adjunto`;
    } else {
        grupoEditable.classList.remove('d-none');
        botonDescarga.classList.add('d-none');
        botonAdjuntar.disabled = tieneArchivo;
        botonEliminar.disabled = !tieneArchivo;
    }
}
