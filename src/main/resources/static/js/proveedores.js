/* static/js/proveedores.js */

/**
 * Módulo de Proveedores: catálogo, búsqueda, alta, detalle, edición y baja.
 *
 * El modal opera en tres modos: 'crear', 'detalle' (solo lectura) y 'editar'.
 *
 * Los nombres incluyen "Proveedor" porque los scripts de los módulos comparten el ámbito global.
 */

/** Qué muestra el modal en cada modo: título, si los campos son de solo lectura y qué botones se ven. */
const MODOS_PROVEEDOR = {
    crear:   { titulo: 'Nuevo Proveedor',      soloLectura: false, botones: ['btn-guardar'] },
    detalle: { titulo: 'Detalle de Proveedor', soloLectura: true,  botones: ['btn-eliminar', 'btn-editar'] },
    editar:  { titulo: 'Editar Proveedor',     soloLectura: false, botones: ['btn-cancelar', 'btn-guardar'] }
};

/** Todos los botones del pie del modal que se muestran u ocultan según el modo. */
const BOTONES_MODAL_PROVEEDOR = ['btn-eliminar', 'btn-cancelar', 'btn-editar', 'btn-guardar'];

let paginaActualProveedores = 0;
let modalProveedor = null;
let modoProveedor = 'crear';

// ==========================================
// INICIALIZACIÓN
// ==========================================

/**
 * Inicializa el módulo cada vez que se inyecta su HTML.
 */
function inicializarProveedores() {
    configurarModalProveedor();
    configurarEventosProveedores();
    cargarPaginaProveedores(0);
}

document.addEventListener('modulo-proveedores-cargado', inicializarProveedores);
inicializarProveedores();

/** Crea el modal de Bootstrap (sin cierre accidental) y limpia el formulario cada vez que se cierra. */
function configurarModalProveedor() {
    const elementoModal = document.getElementById('modal-proveedor');

    modalProveedor = new bootstrap.Modal(elementoModal, { backdrop: 'static', keyboard: false });
    elementoModal.addEventListener('hidden.bs.modal', limpiarFormularioProveedor);
}

/** Enlaza los botones y el buscador, con debounce de 500 ms. */
function configurarEventosProveedores() {
    document.getElementById('btn-nuevo-proveedor').addEventListener('click', abrirModalNuevoProveedor);
    document.getElementById('btn-eliminar').addEventListener('click', confirmarEliminacionProveedor);
    document.getElementById('btn-cancelar').addEventListener('click', cancelarEdicionProveedor);
    document.getElementById('btn-editar').addEventListener('click', () => configurarModoProveedor('editar'));
    document.getElementById('btn-guardar').addEventListener('click', guardarProveedor);

    document.getElementById('input-busqueda-proveedores').addEventListener('input', Utils.debounce(() => {
        // Al buscar siempre se vuelve a la primera página.
        cargarPaginaProveedores(0);
    }, 500));
}

// ==========================================
// LISTADO Y BÚSQUEDA
// ==========================================

/**
 * Carga una página del catálogo; el servidor resuelve paginación y orden.
 *
 * @param {number} pagina - Número de página, desde 0.
 */
async function cargarPaginaProveedores(pagina) {
    paginaActualProveedores = pagina;

    const filtro = { texto: obtenerTextoBusquedaProveedores() };

    try {
        const respuesta = await api.post(`/proveedores/buscar?page=${pagina}&size=50&sort=nombre,asc`, filtro);
        renderizarTablaProveedores(respuesta.content);
        Utils.renderizarPaginacion(respuesta, 'paginacion-proveedores', 'info-paginacion', cargarPaginaProveedores);
    } catch (error) {
        // api.js ya mostró el mensaje de error al usuario.
    }
}

/** Texto escrito en el buscador, sin espacios laterales; null si está vacío (significa "sin filtro"). */
function obtenerTextoBusquedaProveedores() {
    const texto = document.getElementById('input-busqueda-proveedores').value.trim();
    return texto === '' ? null : texto;
}

/** Dibuja las filas de la tabla del catálogo, o un aviso si no hay resultados. */
function renderizarTablaProveedores(proveedores) {
    const cuerpoTabla = document.getElementById('tbody-proveedores');
    cuerpoTabla.innerHTML = '';

    if (proveedores.length === 0) {
        cuerpoTabla.appendChild(crearFilaSinProveedores());
        return;
    }

    proveedores.forEach(proveedor => cuerpoTabla.appendChild(crearFilaProveedor(proveedor)));
}

/**
 * Construye la fila de un proveedor. Se usa textContent para que los datos no se interpreten como
 * HTML.
 */
function crearFilaProveedor(proveedor) {
    const fila = document.createElement('tr');
    fila.className = 'align-middle';
    fila.style.cursor = 'pointer';
    fila.addEventListener('click', () => abrirModalDetalleProveedor(proveedor.id));

    const celdaNombre = document.createElement('td');
    celdaNombre.className = 'fw-bold';
    celdaNombre.textContent = proveedor.nombre;

    const celdaRfc = document.createElement('td');
    celdaRfc.textContent = proveedor.rfc;

    fila.append(celdaNombre, celdaRfc);
    return fila;
}

/** Fila que se muestra cuando la búsqueda no encuentra proveedores. */
function crearFilaSinProveedores() {
    const fila = document.createElement('tr');

    const celda = document.createElement('td');
    celda.colSpan = 2;
    celda.className = 'text-center text-muted';
    celda.textContent = 'No se encontraron proveedores.';

    fila.appendChild(celda);
    return fila;
}

// ==========================================
// MODAL: MODOS Y FORMULARIO
// ==========================================

/**
 * Pone el modal en el modo indicado ('crear', 'detalle' o 'editar'): cambia el título, bloquea
 * o habilita los campos y muestra solo los botones que corresponden (ver MODOS_PROVEEDOR).
 * El asterisco de los campos obligatorios solo aparece cuando el formulario es editable.
 */
function configurarModoProveedor(modo) {
    modoProveedor = modo;
    const configuracion = MODOS_PROVEEDOR[modo];

    document.getElementById('modal-title').textContent = configuracion.titulo;

    document.querySelectorAll('#form-proveedor input').forEach(campo => {
        campo.readOnly = configuracion.soloLectura;
    });

    document.querySelectorAll('#form-proveedor .label-req').forEach(etiqueta => {
        etiqueta.classList.toggle('required-field', !configuracion.soloLectura);
    });

    BOTONES_MODAL_PROVEEDOR.forEach(idBoton => {
        const debeVerse = configuracion.botones.includes(idBoton);
        document.getElementById(idBoton).classList.toggle('d-none', !debeVerse);
    });
}

/**
 * Vacía el formulario, incluidos los campos ocultos que reset() no restaura.
 */
function limpiarFormularioProveedor() {
    document.getElementById('form-proveedor').reset();
    document.getElementById('prov-id').value = '';
    document.getElementById('prov-version').value = '';
}

/** Carga un proveedor en el formulario, incluida la versión usada para detectar conflictos. */
function cargarProveedorEnFormulario(proveedor) {
    document.getElementById('prov-id').value = proveedor.id;
    document.getElementById('prov-version').value = proveedor.version;
    document.getElementById('prov-nombre').value = proveedor.nombre;
    document.getElementById('prov-rfc').value = proveedor.rfc;
    document.getElementById('prov-razon-social').value = proveedor.razonSocial || '';
    document.getElementById('prov-telefono').value = proveedor.telefono || '';
    document.getElementById('prov-correo').value = proveedor.correo || '';
}

/** Abre el modal vacío para dar de alta un proveedor. */
function abrirModalNuevoProveedor() {
    limpiarFormularioProveedor();
    configurarModoProveedor('crear');
    modalProveedor.show();
}

/**
 * Muestra el detalle consultando el servidor para obtener la versión vigente.
 */
async function abrirModalDetalleProveedor(id) {
    try {
        const proveedor = await api.get(`/proveedores/${id}`);
        cargarProveedorEnFormulario(proveedor);
        configurarModoProveedor('detalle');
        modalProveedor.show();
    } catch (error) {
        // api.js ya mostró el mensaje de error al usuario.
    }
}

/**
 * Descarta los cambios y vuelve a consultar el proveedor.
 */
async function cancelarEdicionProveedor() {
    const id = document.getElementById('prov-id').value;

    try {
        const proveedor = await api.get(`/proveedores/${id}`);
        cargarProveedorEnFormulario(proveedor);
        configurarModoProveedor('detalle');
    } catch (error) {
        // api.js ya mostró el mensaje de error al usuario.
    }
}

// ==========================================
// GUARDAR Y ELIMINAR
// ==========================================

/** Lee los campos del formulario y arma el objeto que espera el backend (ProveedorDTO). */
function leerFormularioProveedor() {
    const id = document.getElementById('prov-id').value;

    return {
        nombre: document.getElementById('prov-nombre').value.trim(),
        rfc: document.getElementById('prov-rfc').value.trim().toUpperCase(),
        razonSocial: document.getElementById('prov-razon-social').value.trim(),
        telefono: document.getElementById('prov-telefono').value.trim(),
        correo: document.getElementById('prov-correo').value.trim(),
        // Al crear se envía 0; al editar, la versión consultada por el usuario.
        version: id ? parseInt(document.getElementById('prov-version').value, 10) : 0
    };
}

/**
 * Comprueba campos obligatorios y longitud del RFC antes de enviar; el backend vuelve a validar.
 * Las longitudes máximas las limita el atributo maxlength.
 *
 * @returns {boolean} true si los datos son válidos.
 */
function validarDatosProveedor(datos) {
    if (!datos.nombre) {
        Utils.mostrarAlerta('Obligatorio', 'El Nombre (Alias) es obligatorio.');
        return false;
    }
    if (!datos.rfc) {
        Utils.mostrarAlerta('Obligatorio', 'El RFC es obligatorio.');
        return false;
    }
    if (datos.rfc.length !== 12 && datos.rfc.length !== 13) {
        Utils.mostrarAlerta('Longitud inválida', 'El RFC debe tener 12 o 13 caracteres.');
        return false;
    }
    return true;
}

/**
 * Crea o actualiza el proveedor y recarga la página actual.
 */
async function guardarProveedor() {
    const id = document.getElementById('prov-id').value;
    const datos = leerFormularioProveedor();

    if (!validarDatosProveedor(datos)) {
        return;
    }

    try {
        if (modoProveedor === 'editar') {
            await api.put(`/proveedores/${id}`, datos);
            Utils.mostrarAlerta('Actualizado', 'Proveedor guardado correctamente.', 'success', 1500);
        } else {
            await api.post('/proveedores', datos);
            Utils.mostrarAlerta('Registrado', 'Proveedor dado de alta.', 'success', 1500);
        }

        modalProveedor.hide();
        cargarPaginaProveedores(paginaActualProveedores);

    } catch (error) {
        manejarErrorAlGuardarProveedor(error);
    }
}

/**
 * Ante un conflicto de concurrencia al editar, cierra el modal y recarga porque los datos están
 * desactualizados. En otros errores conserva lo capturado para corregir y reintentar.
 */
function manejarErrorAlGuardarProveedor(error) {
    const hayConflictoDeConcurrencia = error.status === 409 && modoProveedor === 'editar';

    if (hayConflictoDeConcurrencia) {
        modalProveedor.hide();
        cargarPaginaProveedores(paginaActualProveedores);
    }
}

/**
 * Solicita confirmación y aplica la baja lógica; el historial de compras se conserva. Si la
 * página queda vacía, regresa a la anterior.
 */
async function confirmarEliminacionProveedor() {
    const id = document.getElementById('prov-id').value;
    const nombre = document.getElementById('prov-nombre').value;

    const confirmacion = await Utils.confirmarAccion({
        titulo: '¿Dar de baja?',
        texto: `El proveedor "${nombre}" será eliminado del catálogo.`,
        colorConfirmar: '#dc3545',
        colorCancelar: '#212529',
        textoConfirmar: 'Sí, eliminar'
    });

    if (!confirmacion.isConfirmed) {
        return;
    }

    try {
        await api.delete(`/proveedores/${id}`);
        Utils.mostrarAlerta('Eliminado', 'Baja exitosa.', 'success', 1500);
        modalProveedor.hide();

        const filasEnPantalla = document.querySelectorAll('#tbody-proveedores tr').length;
        const eraLaUltimaFilaDeLaPagina = filasEnPantalla === 1 && paginaActualProveedores > 0;
        cargarPaginaProveedores(eraLaUltimaFilaDeLaPagina ? paginaActualProveedores - 1 : paginaActualProveedores);

    } catch (error) {
        // api.js ya mostró el mensaje de error al usuario.
    }
}
