/* static/js/app.js */

/**
 * Contenedor principal (menu.html): muestra el usuario, cambia de módulo sin recargar la página
 * y cierra la sesión.
 *
 * Cada módulo inyecta su fragmento /html/{modulo}.html. Su script se carga una sola vez; en visitas
 * posteriores se emite "modulo-{modulo}-cargado" para reinicializarlo sobre el nuevo HTML.
 */
document.addEventListener('DOMContentLoaded', () => {
    mostrarNombreDeUsuario();
    configurarMenuDeModulos();
    configurarLogout();
});

/**
 * Muestra el nombre del usuario a partir de los datos guardados al iniciar sesión. Si no existen,
 * regresa al login. Es una protección de interfaz: el control de acceso lo aplica el backend.
 */
function mostrarNombreDeUsuario() {
    const sesionGuardada = localStorage.getItem('erp_session');

    if (!sesionGuardada) {
        window.location.href = '/index.html';
        return;
    }

    try {
        const sesion = JSON.parse(sesionGuardada);
        document.getElementById('user-name-display').textContent = sesion.nombre;
    } catch (error) {
        console.error('Error parseando la sesión local.');
    }
}

/** Hace que cada opción del menú (atributo data-modulo) cargue su módulo al hacer clic. */
function configurarMenuDeModulos() {
    document.querySelectorAll('[data-modulo]').forEach(enlace => {
        enlace.addEventListener('click', (evento) => {
            evento.preventDefault();
            cargarModulo(enlace.getAttribute('data-modulo'));
            marcarModuloActivo(enlace);
        });
    });
}

/** Resalta en el menú el módulo que se está viendo y quita el resaltado a los demás. */
function marcarModuloActivo(enlaceActivo) {
    document.querySelectorAll('[data-modulo]').forEach(enlace => enlace.classList.remove('active'));
    enlaceActivo.classList.add('active');
}

/**
 * Cierra la sesión en el servidor. Los datos locales se eliminan aunque la petición falle, para
 * que el usuario pueda salir.
 */
function configurarLogout() {
    document.getElementById('btn-logout').addEventListener('click', async () => {
        try {
            await api.post('/auth/logout');
        } catch (error) {
            console.warn('Fallo al cerrar sesión en el servidor; se destruye la sesión local de todas formas.');
        } finally {
            localStorage.removeItem('erp_session');
            window.location.href = '/index.html';
        }
    });
}

/**
 * Carga el HTML de un módulo y activa su script. Si la sesión expiró, redirige al login.
 *
 * @param {string} moduloNombre - 'proveedores', 'compras' o 'reportes'.
 */
async function cargarModulo(moduloNombre) {
    const contenedor = document.getElementById('app-content');

    try {
        const response = await fetch(`/html/${moduloNombre}.html`);

        if (response.status === 401 || response.status === 403) {
            window.location.href = '/index.html';
            return;
        }
        if (!response.ok) {
            throw new Error('Módulo no encontrado');
        }

        contenedor.innerHTML = await response.text();
        activarScriptDelModulo(moduloNombre);

    } catch (error) {
        console.error('Error cargando el módulo:', error);
        contenedor.innerHTML = '<div class="alert alert-danger">Error cargando la vista solicitada.</div>';
    }
}

/**
 * Carga el script la primera vez; después solo emite el evento de reinicialización.
 */
function activarScriptDelModulo(moduloNombre) {
    const idScript = `script-${moduloNombre}`;

    if (document.getElementById(idScript)) {
        document.dispatchEvent(new Event(`modulo-${moduloNombre}-cargado`));
        return;
    }

    const script = document.createElement('script');
    script.id = idScript;
    script.src = `/js/${moduloNombre}.js`;
    document.body.appendChild(script);
}
