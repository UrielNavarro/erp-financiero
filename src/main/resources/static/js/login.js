/* static/js/login.js */

/**
 * Pantalla de inicio de sesión.
 *
 * No valida campos vacíos ni formato: el servidor responde con un mensaje genérico que no revela qué
 * dato falló.
 */
document.addEventListener('DOMContentLoaded', () => {
    const formulario = document.getElementById('form-login');

    if (formulario) {
        formulario.addEventListener('submit', manejarEnvioLogin);
    }
});

/**
 * Envía las credenciales y, si son válidas, guarda los datos básicos del usuario. La contraseña
 * no se recorta porque los espacios pueden formar parte de ella.
 */
async function manejarEnvioLogin(evento) {
    evento.preventDefault();

    const botonIngresar = evento.target.querySelector('button[type="submit"]');

    const credenciales = {
        correo: document.getElementById('correo').value.trim(),
        contrasenia: document.getElementById('contrasena').value
    };

    // Se deshabilita el botón mientras se espera la respuesta para evitar envíos dobles.
    botonIngresar.disabled = true;

    try {
        const usuario = await api.post('/auth/login', credenciales);

        // Datos mínimos que usa la interfaz.
        const datosDeSesion = {
            correo: usuario.correo,
            nombre: usuario.nombre || 'Usuario'
        };
        localStorage.setItem('erp_session', JSON.stringify(datosDeSesion));

        window.location.href = '/menu.html';

    } catch (error) {
        console.warn('Autenticación fallida', error);
        botonIngresar.disabled = false;
    }
}
