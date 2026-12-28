/* static/js/api.js */

const API_BASE_URL = '/api';

/**
 * Cliente HTTP común para las llamadas al backend.
 *
 *  - Envía JSON o multipart según el contenido.
 *  - Redirige al login cuando la sesión expira (401/403).
 *  - Muestra los errores del servidor y lanza una excepción para que el módulo decida el flujo.
 *
 * En un bloque catch, error.status distingue el caso: 409 es un conflicto de datos, 400 un rechazo
 * por validación o regla de negocio, y undefined una falla de red.
 */
const api = {

    /**
     * Ejecuta una petición y devuelve el JSON de la respuesta.
     *
     * @param {string} endpoint - Ruta posterior a /api (por ejemplo '/proveedores/5').
     * @param {string} method - GET, POST, PUT o DELETE.
     * @param {Object|FormData|null} data - Cuerpo de la petición.
     * @param {boolean} isMultipart - true cuando data es un FormData.
     * @returns {Promise<Object|null>} JSON recibido, o null si no hay cuerpo.
     * @throws {Error} Error con la propiedad "status" cuando el servidor responde con error.
     */
    request: async (endpoint, method = 'GET', data = null, isMultipart = false) => {
        const opciones = { method, headers: {} };

        if (data) {
            if (isMultipart) {
                // El navegador define el Content-Type con su "boundary".
                opciones.body = data;
            } else {
                opciones.headers['Content-Type'] = 'application/json';
                opciones.body = JSON.stringify(data);
            }
        }

        let response;
        try {
            response = await fetch(`${API_BASE_URL}${endpoint}`, opciones);
        } catch (errorDeRed) {
            console.error('Fallo de red crítico:', errorDeRed);
            Utils.mostrarAlerta('Error de Red', 'Imposible conectar con el servidor.', 'error');
            throw errorDeRed;
        }

        if (!response.ok) {
            await api.handleError(response);

            // El mensaje ya se mostró al usuario; el llamador distingue el caso con error.status.
            const errorApi = new Error(`Error HTTP ${response.status}`);
            errorApi.status = response.status;
            throw errorApi;
        }

        // Las respuestas 204 y los 200 sin cuerpo (como el logout) no traen JSON que leer.
        const textoRespuesta = await response.text();
        return textoRespuesta ? JSON.parse(textoRespuesta) : null;
    },

    /**
     * Muestra el mensaje de error del backend. Ante una sesión expirada fuera del login, redirige a
     * la pantalla de acceso.
     */
    handleError: async (response) => {
        const ruta = window.location.pathname;
        const estaEnLogin = (ruta === '/' || ruta === '/index.html');

        if ((response.status === 401 || response.status === 403) && !estaEnLogin) {
            window.location.href = '/index.html';
            return;
        }

        let mensaje = 'Ocurrió un error inesperado en el servidor.';
        try {
            const errorDto = await response.json();
            mensaje = errorDto.message || errorDto.error || mensaje;
        } catch (e) {
            // La respuesta no era JSON: se conserva el mensaje genérico.
        }

        let titulo = 'Error de Operación';
        if (response.status === 401) titulo = 'Acceso Denegado';
        if (response.status === 400) titulo = 'Datos Inválidos';
        if (response.status === 409) titulo = 'Conflicto de Datos';
        if (response.status === 413) titulo = 'Archivo Demasiado Grande';

        Utils.mostrarAlerta(titulo, mensaje, 'error');
    },

    get: (endpoint) => api.request(endpoint),
    post: (endpoint, data, isMultipart = false) => api.request(endpoint, 'POST', data, isMultipart),
    put: (endpoint, data, isMultipart = false) => api.request(endpoint, 'PUT', data, isMultipart),
    delete: (endpoint) => api.request(endpoint, 'DELETE')
};
