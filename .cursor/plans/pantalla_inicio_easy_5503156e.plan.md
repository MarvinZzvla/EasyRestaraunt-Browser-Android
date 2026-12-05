---
name: Pantalla inicio Easy
overview: La app dejará de entrar sola a la URL guardada. Al abrirse desde cero mostrará una pantalla de inicio con el logo y un botón para entrar, más un modal de ajustes (URL y tiempo de espera, 30 s por defecto) para que un fallo de red no deje la pantalla en blanco varios minutos.
todos:
  - id: datastore-timeout
    content: Guardar URL y timeout (default 30 s) en UrlDataStore
    status: completed
  - id: home-settings-ui
    content: Pantalla de inicio con logo, botón Entrar y modal de ajustes con tuerca
    status: completed
  - id: load-timeout
    content: Cargar el WebView con cuenta atrás, oculto hasta que la página esté lista, y volver al inicio si hay error o se agota el tiempo
    status: completed
isProject: false
---

# Pantalla de inicio y ajustes de Easy Restaurant

## Problema actual

En [MainActivity.kt](app/src/main/java/com/vendetta/rinconcitoencantador/MainActivity.kt), si hay una URL en DataStore la app abre el WebView de inmediato. No hay forma de cambiar la dirección sin borrar datos, y si el servidor no responde el WebView se queda en blanco hasta que Android reporte el error (a menudo uno o dos minutos).

## Flujo nuevo

Al abrir la app desde cero (proceso nuevo) siempre se muestra la pantalla de inicio. La URL guardada ya no carga sola. Si la app solo estuvo en segundo plano y el WebView sigue vivo, se mantiene la página y sigue el refresco actual a los 2 minutos.

```mermaid
flowchart TD
    coldStart[Apertura desde cero] --> home[Pantalla inicio]
    home --> gear[Tuerca]
    gear --> settings[Modal de ajustes]
    settings --> home
    home --> enter[Entrar al sistema]
    enter --> loading[Conectando con limite]
    loading -->|pagina lista| web[WebView]
    loading -->|timeout o error| home
    web -->|atras| home
```

## Pantalla de inicio

Fondo blanco, contenido centrado, colores del logo (naranja y gris oscuro):

- Tuerca arriba a la derecha. Abre el modal de ajustes. No se abre sola.
- Logo del negocio en el centro.
- Título **Easy Restaurant**.
- Botón grande **Entrar al sistema**.
- Si no hay dirección guardada, el botón abre el modal y pide configurarla antes de cargar.

## Modal de ajustes

Diálogo con:

- Campo de dirección. Se acepta con o sin `http://` / `https://`; si falta el esquema se usa `http://`.
- Tiempo de espera en segundos, valor inicial **30**, ajustable (por ejemplo de 10 a 120).
- Botones **Cancelar** y **Guardar**.

Se guarda en el mismo DataStore de [UrlDataStore.kt](app/src/main/java/com/vendetta/rinconcitoencantador/UrlDataStore.kt): la URL que ya existe y un entero nuevo para el timeout. Si no hay timeout guardado, se usa 30.

## Carga con límite de tiempo

Al pulsar **Entrar al sistema**:

- Se muestra una pantalla de “Conectando…” con el logo, un indicador y el tiempo restante. El WebView carga detrás, pero no se muestra en blanco.
- Un temporizador usa el valor guardado. Si `onPageFinished` no llega a tiempo, se llama `stopLoading()` y se vuelve al inicio con un mensaje claro.
- Si `onReceivedError` falla en el documento principal, se vuelve al inicio de inmediato, sin esperar el timeout.
- Si la página carga bien, se muestra el WebView a pantalla completa.
- El botón Atrás del sistema regresa al inicio en lugar de cerrar la app, para poder cambiar la URL o reintentar.

Se conserva el refresco al volver de una suspensión larga cuando el usuario ya está dentro del sistema.
