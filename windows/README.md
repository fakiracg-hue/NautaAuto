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
