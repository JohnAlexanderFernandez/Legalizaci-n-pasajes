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
un autobús.
