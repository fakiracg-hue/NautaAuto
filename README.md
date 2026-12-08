# Nauta Auto

App Android que detecta el portal cautivo de ETECSA e inicia sesión automáticamente.

## Advertencia legal
Automatizar el acceso puede infringir los términos de servicio de ETECSA y provocar sanciones
o el bloqueo de la cuenta. Úsela solo con su propia cuenta y bajo su responsabilidad.
No está afiliada a ETECSA. La sesión abierta **consume saldo/tiempo**.

## Compilación
1. Android Studio Hedgehog (2023.1.1) o superior, JDK 17 y SDK 34. La app funciona desde Android 9 (API 28).
2. *File > Open* sobre la carpeta `NautaAuto` y sincronice (la primera vez descarga dependencias).
3. Si falta `gradlew`, ejecute `gradle wrapper --gradle-version 8.2` o deje que Android Studio use Gradle 8.2.
4. APK: `./gradlew assembleDebug` → `app/build/outputs/apk/debug/`.
5. Tests: `./gradlew testDebugUnitTest`.

## Primer uso
1. Conéctese al Wi-Fi Nauta y guarde sus credenciales.
> La huella se fija sola la primera vez que se ve el portal: hágalo en una red Nauta de confianza.

2. Si aparece "Certificado no confiable": Ajustes > *Leer certificado del portal*, compare la huella
   SHA-256 con la que muestra el navegador y acéptela. Si el certificado cambia, repita la comparación.
3. Pulse *Conectar ahora*. Active el modo automático solo cuando el manual funcione.

## Decisiones
- **Cookies en memoria**: solo valen para la sesión actual. Los datos de cierre de sesión se guardan cifrados.
- **`logout.html`**: se descarta la sesión y se reintenta una vez con un formulario nuevo.
- **Datos móviles**: el tráfico se ata a Wi-Fi/Ethernet. Si el portal no responde, reintento exponencial.
- **TLS**: se aceptan los certificados del sistema o el que usted fije; nunca "todos".
- **Dominio**: las credenciales solo se envían a `https://secure.etecsa.net:8443`.
- La acción del formulario se lee del HTML (normalmente `/LoginServlet`).
- `ATTRIBUTE_UUID` suele llegar en la respuesta del login; los campos ocultos del formulario se reenvían todos.

## Limitaciones
- El protocolo se basa en clientes de código abierto (p. ej. ateijelo/nauta-cli); no se probó contra el portal real.
- Se muestra el tiempo restante, no el saldo en CUP.
- En segundo plano la verificación es cada 15 min como mínimo y el sistema puede retrasarla.
  El cambio de red se detecta al instante solo con la app viva.
- Con una VPN activa el portal puede no ser accesible: desactívela para iniciar sesión.
- Si cierra sesión desde otro sitio, el modo automático volverá a conectar mientras esté activado.
- `security-crypto` está marcada como obsoleta por Google.

## Reconexión automática
Con "Conectar automáticamente" activado, un servicio en primer plano reintenta sin límite
(5, 10, 20, 40 y luego cada 60 s) y revisa cada 30 s cuando hay conexión. Se detiene ante
errores de clave, saldo o bloqueo, de certificado o de destino no autorizado.

## Variantes y avisos
- `android5`: Android 5.0 (API 21) o superior. `android9`: Android 9 (API 28) o superior.
- En Android 5 y 6 la librería de cifrado no usa Android Keystore: las credenciales quedan cifradas con menos protección.
- Avisos de voz: notificación y frase hablada al perder, reconectar y recuperar la conexión. Usa el motor de voz
  del teléfono (idioma español). Android no indica el género de las voces: se prefiere una voz femenina por su
  nombre y, si no hay, se sube el tono. Para cambiarla: Ajustes del sistema > Salida de texto a voz.

## Activación
Al abrir la app por primera vez pide una clave de activación. Sin ella no se conecta (ni en segundo plano). Solo se guarda su huella SHA-256; es un freno ligero, no una licencia segura.

## Créditos
Aplicación desarrollada y distribuida por **JCell Taller de Telefonía Móvil**. Creador: **Adiel Chirolde García**.

## Comportamiento
- La reconexión automática es **permanente**: no hay interruptor. Se reinicia al encender el teléfono.
- Se detiene solo si el portal rechaza usuario/contraseña, saldo o cuenta (para no bloquearla); se reanuda al guardar datos o pulsar "Conectar ahora".
- "Desconectar" cierra la sesión y apaga la reconexión de forma permanente (también tras reiniciar el teléfono) hasta que se pulse "Conectar ahora".
- El certificado del portal se obtiene y se renueva automáticamente. Compromiso: una red falsa con el mismo nombre podría presentar otro certificado y la app lo aceptaría; úsela en redes de confianza.
- El tiempo restante avanza cada segundo y se resincroniza con el portal cada 30 s.

## Nuevas funciones

- **Varias cuentas**: guarda todas las cuentas Nauta que quieras (cifradas). Si la cuenta en uso se queda sin tiempo o saldo, la app pasa sola a la siguiente; si fallan todas, se detiene para no bloquearlas. Se puede elegir la cuenta a mano con "Usar".
- **Aviso de poco tiempo**: notificación y voz cuando queden 5, 10, 15 o 30 minutos (a elegir), una sola vez por sesión. El registro anota cuánto duró cada conexión.
- **Acceso rápido**: botón en los ajustes rápidos (Android 7+), atajos al mantener pulsado el icono (Android 7.1+) y widget de pantalla de inicio con los botones Conectar y Desconectar.
