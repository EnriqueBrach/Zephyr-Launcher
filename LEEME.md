# Zephyr Launcher 1.0.0 — Parche 7

Launcher Android desde cero (Kotlin, sin AndroidX, sin permiso de INTERNET, sin ads ni analíticas).
Paquete: `com.launcher.zephyr` · versionName `1.0.0` · versionCode `8` · APK release ≈ **447 KB**.

## Qué cambia en el Parche 7

**El tirón del cajón, para de verdad.** Con el Parche 6 las etiquetas ya iban en memoria, pero al
deslizar rápido el cajón seguía tirando, y el diagnóstico exacto (confirmado revisando el código)
fue este: aunque el icono ya estuviera en la caché, el enlace de cada fila volvía a llamar al método
que resuelve iconos (`icon` → `baseIcon`) en el hilo principal, y ese método **no devuelve la caché
directamente** — la consulta otra vez dentro del propio resolutor. Si entre las dos consultas el
prefetch del propio cajón (que llena la caché hasta su tope justo a mitad del deslizamiento)
desalojaba la entrada recién consultada, el resolutor caía en su cuerpo de decodificación: resuelve
el icono dinámico y decodifica el bitmap del disco, **en el hilo principal, fila tras fila**. Arreglado
como se pidió:

1. **La caché se usa directamente, sin llamar a ese método**: `iconLater` e `iconIfCached` hacen UNA
   consulta a la caché de memoria y dibujan exactamente lo que les devolvió, mire la caché quien la
   mire después. El resolutor (`icon` / `baseIcon`) queda como método exclusivo del worker: ningún
   enlace puede volver a caer en una decodificación del hilo principal, ni siquiera por carrera.
2. **La carga en segundo plano no se repite**: cada decodificación en curso queda anotada por clave
   (`inFlight`); una fila que reaparece mientras su icono aún carga se apunta a la espera y dibuja
   cuando el worker la tiene, en vez de encolar la misma decodificación otra vez. `prefetchIcons`
   tampoco encola dos veces la misma pantalla (un deslizamiento la pedía una vez por fila) y el
   calentamiento del cajón (`warmDrawer`) pasa por el mismo desduplicador. El loader de un solo hilo
   ejecuta cada icono una vez: los iconos llegan antes y el deslizamiento no espera trabajo que ya
   pidió.
3. **Sin regresar nada de lo del Parche 6**: etiquetas 100 % en memoria en el hilo principal, un
   solo refresco del cajón cuando todas las etiquetas están calentadas (`awaitLabels`), y todo lo
   del Parche 5 en pie (guardián de arranque que se resetea solo tras tres arranques fallidos
   conservando los backups automáticos, importación de backups de Vulcan, home inicial minimalista,
   barra de búsqueda plana, flecha del dock activada y más usadas desactivadas de fábrica).
4. **Ligero y probado**: `versionCode` 8 (instala encima del Parche 6 sin borrar nada, misma firma)
   y **232 tests unitarios en verde**.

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

El archivo `ZephyrLauncher_1.0.0_Patch7.swb` (entregado aparte) importa en Sketchware Pro la **plantilla del proyecto**: nombre "Zephyr Launcher", paquete `com.launcher.zephyr`, versión 1.0.0 (código 8) e icono turquesa de hojas. El launcher nativo completo (43 archivos Kotlin con vistas propias, sin AndroidX) no se puede representar en el sistema de bloques de Sketchware; para el código completo usa este ZIP con Android Studio o la línea de comandos.
