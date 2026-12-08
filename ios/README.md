# NautaAuto para iPhone (iOS 15 o superior)

**Advertencia legal:** automatizar el acceso puede infringir los términos de ETECSA. Úselo solo con su propia
cuenta y bajo su responsabilidad. No está afiliado a ETECSA.

- App SwiftUI, iOS 15+. Credenciales, sesión y huella del certificado en el Llavero de iOS.
- Pide una clave de activación al abrirla (solo se guarda su huella SHA-256: es un freno ligero).
- El certificado del portal se fija la primera vez: hágalo en una red Nauta de confianza.
- Solo usa Wi-Fi para hablar con el portal (nunca datos móviles).

## Limitación importante
iOS suspende las apps en segundo plano: **los reintentos y los avisos funcionan solo con la app abierta**
(pantalla encendida). No existe un equivalente al servicio en primer plano de Android.

## Instalación
El `.ipa` sale **sin firmar** (la firma requiere una cuenta de Apple). Instálelo con AltStore, Sideloadly o similar,
con su Apple ID (con cuenta gratuita caduca a los 7 días).

Compilar: `brew install xcodegen && cd ios && xcodegen generate`, abrir `NautaAuto.xcodeproj`.

## Créditos
Aplicación desarrollada y distribuida por **JCell Taller de Telefonía Móvil**. Creador: **Adiel Chirolde García**.

## Comportamiento
- La reconexión automática es **permanente** (sin interruptor), mientras la app esté abierta; la pantalla no se apaga sola para que iOS no la suspenda.
- Se detiene solo si el portal rechaza usuario/contraseña, saldo o cuenta; se reanuda al guardar datos o pulsar "Conectar ahora".
- **Varias cuentas**: guarda las que quieras en el llavero. Si la cuenta en uso se queda sin tiempo o saldo, pasa sola a la siguiente; si fallan todas, se detiene para no bloquearlas.
- **Aviso de poco tiempo**: notificación y voz cuando queden 5, 10, 15 o 30 minutos (a elegir), una vez por sesión. El registro anota cuánto duró cada conexión.
- **Acceso rápido**: al mantener pulsado el icono aparecen "Conectar" y "Desconectar". También funciona el enlace `nautaauto://connect` y `nautaauto://disconnect`, que se puede usar desde la app Atajos con la acción "Abrir URL".
- "Desconectar" cierra la sesión y apaga la reconexión de forma permanente (también al reiniciar la app) hasta que se pulse "Conectar ahora".
- El certificado del portal se obtiene y se renueva automáticamente. Compromiso: una red falsa con el mismo nombre podría presentar otro certificado y la app lo aceptaría; úsela en redes de confianza.
- El tiempo restante avanza cada segundo y se resincroniza con el portal.
