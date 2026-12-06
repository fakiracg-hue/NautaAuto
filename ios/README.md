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
