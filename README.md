# JCell APN

Aplicación Android que **detecta si el APN `NAUTA` (ETECSA, Cuba) está configurado** y, si no lo está, lo crea con los parámetros correctos o guía al usuario paso a paso.

> Desarrollada y distribuida por **JCell Taller de Telefonía Móvil**.
> Creador: **Adiel Chirolde García**.

## Características

- Pantalla de activación al abrir; el estado se guarda y no se vuelve a pedir.
- Detección del APN `NAUTA`/`nauta` (sin distinguir mayúsculas).
- Creación automática con **root**; sin root, asistente guiado con botón *Copiar* en cada valor.
- Información de la SIM (comprueba MCC 368 / MNC 01).
- Interfaz futurista Material 3 (azul, morado y cian) con anillo de estado animado y transiciones.
- Dos variantes: **android5** (Android 5.0+, API 21) y **android9** (Android 9.0+, API 28).

## Código de activación

```
A90091921D@
```

> El código se compara por su huella SHA-256, pero este README es público si el repositorio lo es. Es solo una barrera ligera, no una protección real.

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
