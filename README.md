# Legalización de pasajes

Aplicación Android para guardar datos del empleado y sus pasajes en el teléfono,
con una plantilla PDF basada en `Formato de pasajes.xlsx`.

## Instalar

Descarga `LegalizacionPasajes.apk` en el teléfono Android y ábrelo para instalarlo.
Si Android lo solicita, permite la instalación desde esa aplicación.

## Usar

1. Guarda el nombre del empleado. Activa **¿Hubo anticipo?** solo si hubo anticipo;
   al activarlo puedes ingresar su valor y fecha.
2. Agrega cada pasaje con fecha, lugar, valor y descripción.
3. Selecciona el período (por defecto, los últimos 15 días). La fecha de
   legalización en el PDF será la fecha final elegida en **Hasta**. Pulsa
   **Generar PDF y compartir**.
4. Elige WhatsApp en el menú para compartir. El PDF también queda en Descargas,
   dentro de `Legalizacion de pasajes`.

El Excel original no se distribuye con el código porque contiene datos
personales; el logo necesario para el PDF sí está incluido como recurso.

La parte superior muestra los pasajes guardados y actualiza la cantidad y el
total acumulado al agregar o eliminar un registro. Los datos se almacenan
localmente en el teléfono. Si no hubo anticipo, su fecha y valor se dejan en
blanco en el PDF. El formato conserva la distribución del Excel, su logo,
encabezado gris, bordes y firma de quien autoriza; los lugares quedan
verticalmente alineados con sus valores. El icono de la aplicación representa
una motocicleta. La pantalla principal también muestra el logo de Procytec.

## Avisos de actualizaciones Android

La aplicación consulta GitHub cada seis horas y muestra una notificación cuando
encuentra una publicación con un `versionCode` superior al instalado. Al tocar
el aviso se descarga la APK desde GitHub; Android solicita confirmar la
instalación y puede pedir permiso para instalar desde esa fuente. Permite las
notificaciones cuando la aplicación lo solicite.

Para publicar una actualización, incrementa `versionCode` en `app/build.gradle`,
compila la APK y reemplaza `LegalizacionPasajes.apk` en la raíz del repositorio.
Al subir ese archivo a `main`, GitHub Actions crea la publicación y adjunta la
APK. Mantén la misma clave de firma usada para instalar la aplicación; sin ella,
Android no aceptará la APK como actualización. Las instalaciones anteriores a
la versión que incorpora esta comprobación deben actualizarse manualmente una
vez.

## Instalar en iPhone o iPad

El proyecto también incluye una versión web instalable en iOS dentro de la carpeta
[`ios/`](./ios). iOS no instala directamente el archivo APK de Android.

1. Publica la carpeta `ios` en HTTPS (por ejemplo, GitHub Pages, Netlify o
   cualquier servidor web seguro).
2. Abre la dirección desde Safari.
3. Pulsa **Compartir** y después **Agregar a pantalla de inicio**.

La PWA guarda los datos en el navegador y permite abrir el reporte desde el
menú de impresión de iOS para guardarlo o compartirlo como PDF.
