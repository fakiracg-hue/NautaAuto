# JCell APN

Aplicación Android que **detecta si el APN `NAUTA` (ETECSA, Cuba) está configurado** y, si no lo está, lo crea con los parámetros correctos o guía al usuario paso a paso.

> Desarrollada y distribuida por **JCell Taller de Telefonía Móvil**.
> Creador: **Adiel Chirolde García**.

## Características

- Pantalla de activación con ID de dispositivo; el código se guarda y se verifica en cada inicio.
- Detección del APN `NAUTA`/`nauta` (sin distinguir mayúsculas).
- Creación automática con **root**; sin root, asistente guiado con botón *Copiar* en cada valor.
- Información de la SIM (comprueba MCC 368 / MNC 01).
- Interfaz futurista Material 3 (azul, morado y cian) con anillo de estado animado y transiciones.
- Dos variantes: **android5** (Android 5.0+, API 21) y **android9** (Android 9.0+, API 28).

## Activación por dispositivo

Cada teléfono muestra un **ID de dispositivo** (`XXXX-XXXX`). El cliente te lo envía y tú generas su código con la app **JCell Generador** (ramas `generador-android` y `generador-windows`). El código solo sirve en ese teléfono y solo en esta app.

- Código = 10 símbolos de `HMAC-SHA256(clave, "JCELL|JCELLAPN|ID")`, con formato `XXXXX-XXXXX`.
- La clave maestra se inyecta al compilar desde el secreto de GitHub **`ACTIVATION_SECRET`** (Settings › Secrets and variables › Actions). El generador pide esa misma clave la primera vez y la guarda cifrada.
- Si el secreto no existe, la compilación usa la clave de desarrollo pública `JCELL-DEV-KEY`: sirve para probar, **no** para repartir.

## Parámetros del APN NAUTA

| Campo | Valor |
|---|---|
| Nombre | NAUTA |
| APN | nauta |
| Proxy, Puerto, Usuario, Contraseña, Servidor, MMSC, Proxy MMS, Puerto MMS | No definido |
| MCC / MNC | 368 / 01 |
| Tipo de autenticación | Ninguno |
| Tipo de APN | default |
| Protocolo APN / roaming | IPv4 / IPv4 |
| APN activado | Sí |
| Portadora | Sin especificar |
| MVNO tipo / valor | Ninguno / No definido |

## Automatización sin root con Shizuku

[Shizuku](https://github.com/RikkaApps/Shizuku) deja que una app ejecute comandos con la identidad de `shell` (uid 2000) sin necesidad de root. JCell APN la usa para insertar el APN NAUTA en la base de datos de APN.

**Requisitos:** Android 6.0 o superior, la app Shizuku instalada (`moe.shizuku.privileged.api`) e iniciada (depuración inalámbrica o ADB) y el permiso concedido a JCell APN.

**Flujo en la app**

| Estado de Shizuku | Qué muestra JCell APN |
|---|---|
| Android 5.x | Se oculta; solo configuración manual |
| No instalado | Diálogo explicativo con enlaces a Google Play y al APK |
| Instalado, no iniciado | Botón «Abrir Shizuku» |
| Activo sin permiso | Botón «Autorizar JCell APN» (`Shizuku.requestPermission()`) |
| Activo y autorizado | Botón destacado **Creación Automática (requiere Shizuku)** |

La creación automática inserta el APN con `content insert --uri content://telephony/carriers ...`, lo verifica con `content query` y lo deja como preferido. Si el sistema lo rechaza, la app lo indica y queda disponible la **Configuración Manual** (abre los ajustes de APN y la guía).

> Algunas versiones de Android o ROM restringen la escritura de APN incluso para `shell`. En ese caso la comprobación posterior detecta que el APN no se creó y no muestra un falso éxito.

Archivos: `ShizukuManager.kt` (estado, permiso, conexión), `UserService.kt` + `IUserService.aidl` (servicio que corre con Shizuku), `ApnInstaller` en `RootShell.kt` (alta común para root y Shizuku), `ApnParser` en `ApnConfig.kt`.

## Por qué Android no deja crear el APN directamente

Desde Android 4.2 escribir en la tabla de APN exige el permiso `WRITE_APN_SETTINGS`, que **solo se concede a apps del sistema**. En una instalación normal queda denegado. La app lo resuelve así:

1. **Root**: si el teléfono tiene root, ejecuta `content insert` sobre `content://telephony/carriers`.
2. **Asistente guiado** (sin root): abre *Ajustes de APN* y muestra cada valor con botón de copiar.
3. **Servicio de accesibilidad**: no se incluye. Depende del fabricante y del idioma, se rompe con facilidad y exige un permiso muy invasivo.

Limitaciones conocidas: en Android 10+ algunos fabricantes impiden incluso *leer* los APN (la app lo indica y ofrece la guía); en teléfonos con dos SIM el APN puede crearse pero no quedar seleccionado.

## Estructura

```
app/src/main/AndroidManifest.xml
app/src/main/java/cu/jcell/apn/   ActivationActivity, MainActivity, GuideActivity,
                                  MainViewModel, ApnConfig, ApnReader, RootShell, Activation, ui/
app/src/android5/.../Platform.kt  variante API 21+
app/src/android9/.../Platform.kt  variante API 28+
app/src/main/res/                 layouts, colores, temas, iconos
.github/workflows/android.yml     compilación y pruebas
```

## Logotipo

Los archivos están en `app/src/main/res/`:

- `mipmap-*dpi/ic_launcher.png` y `ic_launcher_round.png`: icono clásico.
- `mipmap-anydpi-v26/ic_launcher.xml`: icono adaptativo (fondo `@color/ic_launcher_background`, primer plano `drawable-nodpi/ic_launcher_foreground.png`, monocromo para Android 13+).
- `drawable-nodpi/logo_mark.png`: logotipo que se ve en las pantallas.

Para cambiarlo, sustituye esos archivos conservando el nombre.

## Compilar

Con Android Studio, o:

```bash
./gradlew assembleAndroid5Debug assembleAndroid9Debug
```

En GitHub, cada *push* a la rama `jcell-apn` compila ambos APK: pestaña **Actions** › última ejecución › **Artifacts**.

## Subir al repositorio existente (sin tocar `main`)

```bash
git clone https://github.com/fakiracg-hue/NautaAuto.git
cd NautaAuto
git switch --orphan jcell-apn      # rama nueva y vacía, independiente de main
# copia aquí los archivos del proyecto JCell APN
git add .
git commit -m "Add JCell APN app"
git push -u origin jcell-apn
```

No uses `git push origin main` desde un `git init` nuevo: reescribiría la historia de `main` y perderías la app anterior.

## Créditos

Desarrollada y distribuida por JCell Taller de Telefonía Móvil. Creador: Adiel Chirolde García.
