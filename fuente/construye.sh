#!/bin/bash
# Genera el Word y el PDF. Requiere: npm install docx (NODE_PATH apuntando a node_modules), LibreOffice y poppler.
set -e
cd "$(dirname "$0")"; N=RapidMex-documento-tecnico; T=$(mktemp -d)
for i in 1 2; do   # la segunda vuelta coloca en el indice las paginas reales
  node genera.js "$T/$N.docx" $([ $i = 2 ] && echo "$T/pag.json")
  soffice --headless --convert-to pdf --outdir "$T" "$T/$N.docx" >/dev/null 2>&1
  python3 - "$T" $N <<'P'
import sys,json,subprocess,re
T,N=sys.argv[1:]; pg=subprocess.check_output(["pdftotext","-layout",f"{T}/{N}.pdf","-"],text=True).split("\f"); r={}
for t in json.load(open("titulos.json")):
    r[t]=next((i+1 for i,p in enumerate(pg) if i>=2 and any(l.strip()==t for l in p.splitlines())),None)
print(r); assert all(r.values()); json.dump(r,open(f"{T}/pag.json","w"))
P
done
cp "$T/$N.docx" "$T/$N.pdf" ..; rm -r "$T" titulos.json
