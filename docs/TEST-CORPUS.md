# Corpus de pruebas independiente de Project Gutenberg

Gutenberg limita las descargas (HTTP 503 con `retry-after` de horas) y los benchmarks necesitan el
mismo corpus en todas las máquinas. Por eso la ingesta puede leer de un espejo local.

## Generar y servir el corpus
```
python scripts/make_sample_corpus.py --count 20 --out corpus
python -m http.server 8000 --directory corpus
```
`corpus/MANIFEST.tsv` guarda el SHA-256 de cada libro (sirve para la reconciliación).
La generación es determinista: mismos argumentos, mismos ficheros en cualquier equipo.

## Usarlo en un worker
```
$env:GUTENBERG_BASE_URL="http://localhost:8000/cache/epub"
```
Sin esa variable se usa `https://www.gutenberg.org/cache/epub`.
En el laboratorio, sirve el corpus desde una máquina y pon su IP en la variable.
Ids por defecto: 1001..1020. Es una dependencia más a declarar en el informe.
