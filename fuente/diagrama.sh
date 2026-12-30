#!/bin/bash
# Convierte un SVG de esta carpeta a PNG recortado de 2200 px. Uso: diagrama.sh arquitectura
set -e; cd "$(dirname "$0")"; T=$(mktemp -d)
soffice --headless --convert-to pdf --outdir "$T" "$1.svg" >/dev/null 2>&1; pdftoppm -r 300 -png -singlefile "$T/$1.pdf" "$T/x"
python3 - "$T/x.png" "$1.png" <<'P'
import sys
from PIL import Image,ImageOps
i=Image.open(sys.argv[1]).convert('RGB'); b=ImageOps.invert(i.convert('L')).point(lambda p:255*(p>20)).getbbox()
i=i.crop((b[0]-6,b[1]-6,b[2]+6,b[3]+6)); i.resize((2200,round(2200*i.height/i.width)),Image.LANCZOS).save(sys.argv[2])
P
rm -r "$T"
