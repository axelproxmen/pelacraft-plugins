# Pelacraft · Plugins para Paper

[Descargar los cinco plugins para ensayo](https://github.com/axelproxmen/pelacraft-plugins/raw/refs/heads/main/descarga/Pelacraft-plugins-0.1.0.zip) · [SHA-256](descarga/SHA256SUMS.txt) · [Pruebas](TESTS.md)

[Pelacraft](https://pelacraft.pages.dev) es un survival de mundo permanente. Este repositorio reúne cinco plugins propios. Cada carpeta se compila en un JAR independiente.

| Plugin | Para qué sirve | Estado |
| --- | --- | --- |
| [PelaRedes](PelaRedes) | Invitación a Discord cada 30 minutos, /discord y /redes | 1.0.0 |
| [PelaEmotes](PelaEmotes) | Seis gestos de partículas con /emotes | 0.1.0 · ensayo |
| [PelaRanks](PelaRanks) | Menú de 10 etapas, 50 rangos, /rangos y /perfil | 0.1.0 · vista previa |
| [PelaJobs](PelaJobs) | Trabajos, misiones, historial de premios y consulta de saldo | 0.1.0 · acreditaciones apagadas |
| [PelaStore](PelaStore) | Tienda en modo catálogo y puente de simulación local | 0.9.0-sim |

## Apoyá el proyecto

Si te gustan los plugins, podés [ayudar a financiar su desarrollo en Ko-fi](https://ko-fi.com/pelacraft). Los aportes son voluntarios y no dan ventajas en el servidor.

[![Apoyá a Pelacraft en Ko-fi](.github/ko-fi.svg)](https://ko-fi.com/pelacraft)

## Compilar

Probado con JDK 25, Node.js 26 y las bibliotecas de un Paper 26.3 ya inicializado. Se necesitan java, javac y jar en el PATH. Usá una carpeta de ensayo. El script lee las bibliotecas del servidor y genera los archivos en build/. No instala plugins ni arranca Paper.

```sh
node build.mjs "/ruta/al/paper" --sin-tienda
```

Para incluir PelaStore, usá la variante siguiente con AuthMe 6, floodgate y PlaceholderAPI presentes en plugins/. El script busca los nombres AuthMe-*.jar, floodgate-spigot*.jar y PlaceholderAPI-*.jar. No se redistribuyen bibliotecas externas.

```sh
node build.mjs "/ruta/al/paper"
```

Ambas variantes ejecutan test/Checks.java con aserciones habilitadas. Copiá solo los JAR deseados en plugins/ con el servidor detenido, evitá duplicados y conservá un respaldo. Antes de usarlo en otro servidor, personalizá la invitación de PelaRedes y la dirección pública del catálogo en PelaStore/StoreCommands.java.

## Cómo probar

- **PelaRedes.** Editá discord y minutos en config.yml. Para agregar canales, reemplazá redes: {} por una sección YAML de nombres y enlaces HTTPS. Solo /redes muestra los adicionales.
- **PelaEmotes.** Abrí /emotes o usá /saludar, /aplaudir, /llorar, /reir, /corazon o /celebrar. Son partículas del juego con un intervalo de cinco segundos. No requiere mods de animación.
- **PelaRanks.** /rangos abre las diez páginas mediante inventarios vanilla. /perfil y /perfil Nombre muestran la cabeza del jugador conectado, su rango de ensayo y estadísticas. Para previsualizar un nivel, otorgá únicamente el permiso específico pelaranks.nivel.N entre 2 y 50 en un entorno de pruebas. Sin asignación se muestra Forastero. Los costos de [config.yml](PelaRanks/config.yml) son propuestas en Pelacoins. No se descuentan monedas, no se consumen objetos ni se migran permisos. Las recompensas, la ceremonia final y los ascensos están pendientes. Revisá los posibles conflictos con otros plugins de rangos antes de instalar.
- **PelaJobs.** /trabajos permite seguir pesca, cosecha y caza. /misiones incluye tres diarias con un bonus, una semanal y una mensual. Las semanas empiezan el lunes en America/Montevideo. Los trabajos se renuevan cada día. Se cuentan peces capturados, cultivos maduros y monstruos de aparición natural con baja atribuida al jugador en survival. Los objetivos y premios de [Tasks.java](PelaJobs/Tasks.java) son valores experimentales. /banco consulta la economía y los cinco últimos premios del plugin. No inspecciona las operaciones de otras tiendas.
- **PelaStore.** El JAR sin el laboratorio ofrece /tienda en modo catálogo. La vinculación, el equipamiento y los pedidos requieren un servicio local separado de Pelacraft, no incluido aquí. No se admiten pagos ni entregas comerciales. No reemplaces tu plugin de tienda con esta simulación.

## Economía y seguridad

PelaJobs usa el proveedor de economía de Vault para evitar un segundo saldo. La configuración inicial impide acreditar. En un laboratorio con el proveedor instalado y autenticación activa, se puede probar con acreditar en true y /misiones cobrar ID o /trabajos cobrar ID. El dinero es exclusivamente del juego. La actividad de cada período se persiste en los datos del jugador. SQLite registra cada intento de pago por UUID, objetivo y período antes de llamar al proveedor.

Si una operación queda pendiente, conciliá manualmente el registro con el proveedor antes de cualquier ajuste. No borres premios.db ni repitas transferencias a ciegas. Antes de activar créditos faltan pruebas con Vault, validación de granjas y cuentas alternativas, revisión del balance y mediciones de carga. No hay venta automática al servidor. La comisión del mercado debe configurarse en el plugin que procesa la compraventa.

## Contribuir

Para reportar problemas usá Issues con la versión de Paper, el plugin y los pasos para reproducir el fallo. Omití contraseñas, tokens, IP privadas y datos personales.
