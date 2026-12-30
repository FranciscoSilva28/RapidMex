# Convierte el Word exportado del documento en linea a contenido.json
import sys,json,zipfile,xml.etree.ElementTree as ET
W="{http://schemas.openxmlformats.org/wordprocessingml/2006/main}"
z=zipfile.ZipFile(sys.argv[1]); d=ET.fromstring(z.read("word/document.xml")); n=ET.fromstring(z.read("word/numbering.xml"))
ab={a.get(W+"abstractNumId"):a.find(f"{W}lvl/{W}numFmt").get(W+"val") for a in n.findall(W+"abstractNum")}
fm={x.get(W+"numId"):ab[x.find(W+"abstractNumId").get(W+"val")] for x in n.findall(W+"num")}
def runs(p):
    o=[]
    for r in p.iter(W+"r"):
        t="".join(e.text or "" if e.tag==W+"t" else "\n" if e.tag==W+"br" else "" for e in r)
        if not t: continue
        pr=r.find(W+"rPr"); st=pr.find(W+"rStyle") if pr is not None else None
        o.append({"t":t,"c":st is not None and st.get(W+"val")=="CodeChar","b":pr is not None and pr.find(W+"b") is not None})
    return o
out=[]
for e in d.find(W+"body"):
    if e.tag==W+"tbl":
        out.append({"k":"tbl","w":[int(g.get(W+"w")) for g in e.find(W+"tblGrid")],
          "rows":[[[r for p in c.findall(W+"p") for r in runs(p)] for c in t.findall(W+"tc")] for t in e.findall(W+"tr")]})
    elif e.tag==W+"p":
        pr=e.find(W+"pPr"); s=pr.find(W+"pStyle") if pr is not None else None; s=s.get(W+"val") if s is not None else ""
        num=e.find(f".//{W}numId"); r=runs(e)
        if any(x.tag.endswith("}drawing") for x in e.iter()): out.append({"k":"img"})
        elif r: out.append({"k":fm[num.get(W+"val")] if num is not None else (s or "p"),"n":num.get(W+"val") if num is not None else None,"r":r})
i=next(i for i,x in enumerate(out) if x["k"]=="Heading2")
json.dump(out[i:],open(sys.argv[2],"w"),ensure_ascii=False,indent=1)
for x in out: print(x["k"],(x.get("r") or [{"t":""}])[0]["t"][:50].replace("\n"," "))
