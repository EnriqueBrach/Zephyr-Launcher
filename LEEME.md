# Zephyr Launcher 1.1.1

Launcher Android desde cero (Kotlin, sin AndroidX, sin permiso de INTERNET, sin ads ni analíticas).
Paquete: `com.launcher.zephyr` · versionName `1.1.1` · versionCode `12` · APK release ≈ **450 KB**.

## Qué cambia en la 1.1.1

**Parche (build 12) — lecciones del HiOS profesional**: el HiOS de un teléfono de gama media es un
fork de AOSP Launcher3 y su truco es uno solo: la caché de iconos (`app_icons.db`) está **caliente
antes de que la rejilla enlace**, y la lista se publica una vez y ya ordenada. Zephyr ya tenía la
caché en disco y la publicación única; este parche cierra los tres huecos que quedaban: el barrido
de iconos con fecha corría en el hilo de los iconos y retrasaba la primera pantalla (iconos que
tardaban segundos); la espera del cajón era una ronda de 300 ms que una pantalla lenta rebasaba
(celdas en blanco a cuentagotas) — ahora son **dos rondas acotadas de 700 ms**; y los badges
redibujaban la rejilla con el dedo en pantalla — ahora esperan al alto, como todo lo demás.

0. **Build 15 — sin parpadeos y bienvenida real**: instalar o desinstalar ya no redibuja el cajón
   (las celdas que siguen mostrando lo mismo conservan icono y texto; la fila de frecuentes y las
   pestañas solo se reconstruyen si cambió su contenido). La bienvenida muestra el **icono real de
   la app, fit-centrado** sobre el resplandor menta (el arte pintado a mano salía como un punto
   verde en algunos equipos). Apertura de apps más rápida: animación de lanzamiento **"system"**
   por defecto (la ventana entra en paralelo, sin esperar el zoom) y el contador de lanzamientos
   se escribe fuera del camino crítico.

1. **El cajón está siempre organizado**: la lista se construye **una sola vez** y con etiquetas
   reales. Antes, con la caché de etiquetas fría, el primer orden salía con nombres de paquete y
   se reordenaba delante del usuario cuando llegaban los nombres verdaderos; ahora la construcción
   espera la pasada de etiquetas (acotada a 600 ms) y sale ya en su orden final. Las etiquetas se
   calientan al arrancar el proceso y tras cada instalación, así que la espera es rara y corta.
2. **Instalar una app ya no "rediseña" el cajón**: `MainActivity` distingue lo que cada tormenta de
   eventos del sistema hizo; una **instalación sola** empalma la app nueva en la lista abierta por
   búsqueda binaria con el propio comparador del cajón (`Drawer.added`) y un único
   `notifyDataSetChanged`: las celdas ya en pantalla re-enlazan con el mismo contenido (nada se
   mueve) y la nueva aparece en su sitio. Pestañas, fila de frecuentes e índice de letras quedan
   en pie. Desinstalaciones, actualizaciones o tormentas mixtas siguen reconstruyendo como antes,
   sin que se vea (el cajón cerrado nunca redibuja).
3. **Reinicio del teléfono**: nuevo receptor `BootWarm` (`BOOT_COMPLETED`, `QUICKBOOT_POWERON`)
   que despierta el proceso y precalienta **todo**: lista de apps, etiquetas y primeras pantallas
   de iconos. Las cachés de etiquetas e iconos (`AppRepo`) son ahora **compartidas por proceso**
   (companion), así que el precalentamiento del arranque llena la misma memoria que usará home.
   El primer frame del launcher ya no lee ni decodifica nada del disco: el launcher del
   dispositivo nunca llega a dibujarse. (La corrección de prioridad HOME 999 del Parche 8 sigue.)
4. **Iconos del menú de mantener pulsado**: la fila grande de la vista general (Fondo, Widgets,
   Páginas, Ajustes, Más) ya no usa el blanco fijo del lanzador original, que desaparecía sobre fondos claros.
   Ahora la **tinta se adapta al brillo del fondo de pantalla en la banda donde vive la fila**
   (blanco sobre oscuro, carbón profundo sobre claro) y un **velo suave** detrás de la fila
   garantiza el contraste en fondos con mezcla de zonas. Glifos más marcados (trazo 2.3) y el sol
   del icono de fondo relleno.
5. **Bienvenida rediseñada**: adiós al charcoal original; ahora es una **brisa mar→pino**
   (degradado #0F2A38→#123D44→#0B1E24), texto niebla y salvia, tecla primaria menta y el glifo Z
   dibujado como **tres trazos de viento** que crecen en secuencia sobre un resplandor menta, con
   dos briznas de aire cruzando al fondo. Los pasos (hola, rol de home, importar/restaurar/empezar
   limpio, revisión de importación, widgets) y toda la funcionalidad quedan intactos.
6. Todo lo anterior (Parches 6–8) sigue en pie: guardián de arranque, carrera de arranque con
   prioridad HOME, "cerrar al abrir una app" desactivado por defecto, cajón que nunca muestra
   iconos cargándose, diálogo de desarrollador con Telegram/YouTube y textos en inglés y español.

## Qué cambia en el Parche 6

**El tirón del cajón, la última pieza que quedaba** (confirmado revisando el Parche 5: los iconos
ya iban en segundo plano, pero el cajón seguía tirando):

1. **Causa raíz real encontrada**: no eran ya los iconos (esos se decodifican fuera del hilo
   principal desde el Parche 5) sino **las etiquetas**. Con la caché de etiquetas aún fría — la
   primera apertura del cajón de cada sesión, y sobre todo tras instalar o actualizar una app —
   el hilo principal hacía, por aplicación: un `stat` del APK, una lectura de disco, y si la
   entrada estaba vieja, **abría el APK entero** para pedirle el nombre. Eso ocurría al construir
   la lista ordenada, al armar el índice de letras y en cada celda que se enlazaba deslizando.
2. **Arreglado de raíz**:
   - `AppRepo.label()` en el hilo principal **solo lee memoria**: nombre personalizado o etiqueta
     ya calentada; mientras tanto muestra el nombre de paquete un instante — nunca disco, nunca APK.
   - Las etiquetas se calientan en el worker **por tandas pequeñas**, así el icono que un bind
     pide deslizando se cuela entre tanda y tanda en vez de esperar detrás de toda la lista.
   - Un solo aviso cuando toda la lista tiene sus etiquetas (`awaitLabels`): el cajón reordena
     una vez, home redibuja una vez — ni una lectura de disco por aplicación.
3. **La fila de "más usadas" de la página Now** ya no decodifica sus ocho iconos en el hilo
   principal: mismo patrón que el cajón (en memoria al instante, si no el worker la rellena).
4. **El AppRepo quedó reordenado** para que se vea a primera vista: arriba, la sección "Icons off
   the UI thread" con `iconLater`, `iconIfCached`, `folderFace`, `prefetchIcons` y `warmDrawer`
   (el API por el que se enlaza cualquier superficie); abajo, separados y marcados, los métodos
   internos del worker (`icon`, `baseIcon`) que un bind nunca debe llamar.
5. Todo lo del Parche 5 sigue en pie: guardián de arranque (`CrashGuard`) que se resetea solo tras
   tres arranques fallidos conservando los backups automáticos, estado guardado blindado,
   importación de backups del lanzador original, home inicial minimalista, barra de búsqueda plana, flecha del
   dock activada y más usadas desactivadas por defecto.
6. **Ligero y probado**: APK ≈ 446 KB, `versionCode` 7 (instala encima del Parche 5 sin borrar
   nada, misma firma) y **232 tests unitarios en verde**.

## Cómo compilar

Requisitos: JDK 17 o superior, Android SDK con `platforms;android-36` y `build-tools;36.0.0`.

```sh
# 1) crea local.properties con la ruta de tu SDK
echo "sdk.dir=/ruta/a/tu/android-sdk" > local.properties

# 2) compila el APK release firmado (usa keystore.properties)
./gradlew --no-daemon testDebugUnitTest assembleRelease
# APK: app/build/outputs/apk/release/app-release.apk
```

Con Android Studio: abre esta carpeta, deja que sincronice y usa Build → Generate Signed APK si prefieres otra firma; para usar la firma incluida basta `assembleRelease`.

## Firma incluida

- `zephyr-release.jks` + `keystore.properties` (storeFile, alias y contraseñas están dentro de `keystore.properties`).
- **Guárdalos**: la misma firma es obligatoria para instalar futuras actualizaciones encima de esta.
- Certificado: CN=Enrique Brach · SHA-256 `fca6928a9722b62af5db71701d583a55aa61ed83fa465943a01c7ce05d2858d1`.

## Estructura

- `app/src/main/java/com/launcher/zephyr/` — todo el launcher en Kotlin (vistas construidas en código, sin XML de layouts).
- `app/src/main/res/` — icono (XML adaptativo + monocromo), strings en inglés y español, temas.
- `app/src/test/` — tests unitarios (todos en verde en esta versión).
- `docs/` — arquitectura, guía, permisos, esquema de backups (`docs/schema/zephyr-backup-2.json`).
- `tools/` — herramientas de rendimiento y pruebas de interfaz.

## Nota sobre Sketchware Pro

El archivo `ZephyrLauncher_1.0.0_Patch6.swb` (entregado junto a este ZIP y al ZIP maestro de la 1.1.1) importa en Sketchware Pro la **plantilla del proyecto**: nombre "Zephyr Launcher", paquete `com.launcher.zephyr`, versión 1.0.0 (código 7) e icono turquesa de hojas. El launcher nativo completo (43 archivos Kotlin con vistas propias, sin AndroidX) no se puede representar en el sistema de bloques de Sketchware; para el código completo usa este ZIP con Android Studio o la línea de comandos.
