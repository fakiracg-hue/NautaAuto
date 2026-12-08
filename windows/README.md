# NautaAuto para Windows

**Advertencia legal:** automatizar el acceso puede infringir los términos de ETECSA.
Úselo solo con su propia cuenta y bajo su responsabilidad. No está afiliado a ETECSA.

- Windows 10 u 11: x64, x86 y ARM64. No requiere instalar .NET ni instalador.
- Credenciales cifradas con DPAPI en `%LOCALAPPDATA%\NautaAuto`.
- El certificado del portal se fija la primera vez: hágalo en una red de confianza.
- Con el modo automático, cerrar la ventana la deja junto al reloj ("Salir" en su menú).
- Si mueve el .exe, vuelva a marcar "Iniciar con Windows".

Compilar: `dotnet publish NautaAuto.App -c Release -r win-x64 --self-contained -p:PublishSingleFile=true`

## Avisos de voz
Al perder, reconectar y recuperar la conexión se muestra una notificación y se dice la frase con una voz
femenina en español del sistema (por ejemplo Sabina o Helena). Si no hay voz en español instalada, usa la
predeterminada: instálela en Configuración > Hora e idioma > Voz. Se puede desactivar en la ventana.

## Activación
Al abrir por primera vez pide una clave de activación; sin ella no inicia. Solo se guarda su huella SHA-256: es un freno ligero, no una licencia segura. "Olvidar credenciales" no la desactiva.

## Créditos
Aplicación desarrollada y distribuida por **JCell Taller de Telefonía Móvil**. Creador: **Adiel Chirolde García**.

## Comportamiento
- La reconexión automática es **permanente** (sin interruptor) y se inicia con Windows. Cerrar la ventana la deja junto al reloj; "Salir" está en su menú.
- Se detiene solo si el portal rechaza usuario/contraseña, saldo o cuenta; se reanuda al guardar datos o pulsar "Conectar ahora".
- **Varias cuentas**: guarda las que quieras (cifradas con Windows). Si la cuenta en uso se queda sin tiempo o saldo, pasa sola a la siguiente; si fallan todas, se detiene para no bloquearlas.
- **Aviso de poco tiempo**: globo y voz cuando queden 5, 10, 15 o 30 minutos (a elegir), una vez por sesión. El registro anota cuánto duró cada conexión.
- **Acceso rápido**: clic derecho en el icono junto al reloj: "Conectar ahora" y "Desconectar" sin abrir la ventana.
- "Desconectar" cierra la sesión y apaga la reconexión de forma permanente (también al reiniciar la app) hasta que se pulse "Conectar ahora".
- El certificado del portal se obtiene y se renueva automáticamente. Compromiso: una red falsa con el mismo nombre podría presentar otro certificado y la app lo aceptaría; úsela en redes de confianza.
- El tiempo restante avanza cada segundo y se resincroniza con el portal.
