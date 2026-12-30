// Genera el Word del documento a partir de contenido.json. Uso: node genera.js salida.docx [paginas.json]
const fs=require('fs'),path=require('path'),D=require('docx');
const here=p=>path.join(__dirname,p),C=JSON.parse(fs.readFileSync(here('contenido.json')));
const pags=process.argv[3]?JSON.parse(fs.readFileSync(process.argv[3])):{};
const F='Times New Roman',COLOR='C55A11',A=D.AlignmentType;
const run=(r,o={})=>new D.TextRun({text:r.t,bold:r.b||o.bold,color:o.color,...(r.c?{font:'Courier New',size:o.code||21}:{}),...(o.size&&!r.c?{size:o.size}:{})});
const png=(f,w)=>{const b=fs.readFileSync(here(f));return new D.ImageRun({type:'png',data:b,transformation:{width:w,height:Math.round(w*b.readUInt32BE(20)/b.readUInt32BE(16))},altText:{name:f,title:f,description:f}})};
const P=(t,o={})=>new D.Paragraph({alignment:A.CENTER,spacing:{before:o.before||0,after:o.after??120},children:[new D.TextRun({text:t,bold:o.b,size:o.s||24,color:o.c})]});
const nb={style:D.BorderStyle.NONE,size:0,color:'FFFFFF'},no={top:nb,bottom:nb,left:nb,right:nb,insideHorizontal:nb,insideVertical:nb};
const cel=(w,k)=>new D.TableCell({width:{size:w,type:D.WidthType.DXA},borders:{top:nb,bottom:nb,left:nb,right:nb},margins:{left:0,right:0},verticalAlign:D.VerticalAlign.CENTER,children:k});
const img=f=>new D.Paragraph({alignment:A.CENTER,children:[png(f,f==='logo-fi.png'?98:108)]});
const raya=(before,after)=>new D.Paragraph({spacing:{before,after},border:{bottom:{style:D.BorderStyle.SINGLE,size:12,color:COLOR,space:1}},children:[]});
// Caratula con tres tamanos: 14 pt (datos), 18 pt (materia y proyecto) y 32 pt (titulo)
const cover=[
 new D.Table({width:{size:9360,type:D.WidthType.DXA},columnWidths:[1700,5960,1700],borders:no,rows:[new D.TableRow({children:[
  cel(1700,[img('logo-unam.png')]),
  cel(5960,[P('Universidad Nacional Autónoma de México',{b:true,s:28,after:140}),P('Facultad de Ingeniería',{s:28,after:0})]),
  cel(1700,[img('logo-fi.png')])]})]}),
 raya(60,0),
 P('Bases de Datos NoSQL',{before:2300,s:36,after:200}),
 P('Proyecto Final',{s:36,after:700}),
 P('“RapidMex”',{b:true,s:64,c:COLOR,after:0}),
 P('Silva Castro Francisco Javier',{before:3300,s:28,after:200}),
 P('Semestre 2027-1',{s:28,after:0}),
 raya(900,0),new D.Paragraph({children:[]})];
// Cuerpo
let h1=0,h2=0,inst=0,last=null;const body=[],toc=[];
const bd={style:D.BorderStyle.SINGLE,size:4,color:'BFBFBF'},bs={top:bd,bottom:bd,left:bd,right:bd};
const anchos={ 'Base de datos':[1640,1700,2720,3300],'Colección':[1760,4000,3600],Llave:[2900,2260,4200],Cass:[3060,3300,3000],Fechas:[1800,4080,3480],Riesgo:[4200,5160]};
C.forEach((x,i)=>{
 if(x.k==='Heading2'||x.k==='Heading3'){
  const top=x.k==='Heading2';if(top){h1++;h2=0}else h2++;
  const t=(top?`${h1}. `:`${h1}.${h2} `)+x.r.map(r=>r.t).join(''),id='_Toc'+(1000+toc.length);
  toc.push({title:t,level:top?1:2,href:id,page:pags[t]||1});
  body.push(new D.Paragraph({heading:top?D.HeadingLevel.HEADING_1:D.HeadingLevel.HEADING_2,children:[new D.Bookmark({id,children:[new D.TextRun(t)]})]}));
 }else if(x.k==='decimal'||x.k==='bullet'){
  if(x.n!==last)inst++;
  body.push(new D.Paragraph({numbering:{reference:x.k,level:0,instance:inst},spacing:{after:C[i+1]&&C[i+1].n===x.n?70:160,line:276},children:x.r.map(r=>run(r))}));
 }else if(x.k==='tbl'){
  const h=x.rows[0].map(c=>c.map(r=>r.t).join('')),w=x.wx||anchos[h[0]==='Tabla'?(h[1].startsWith('Llave')?'Cass':'Tabla3'):h[0]];
  body.push(new D.Table({width:{size:9360,type:D.WidthType.DXA},columnWidths:w,rows:x.rows.map((r,ri)=>new D.TableRow({tableHeader:!ri,cantSplit:true,children:r.map((c,ci)=>new D.TableCell({width:{size:w[ci],type:D.WidthType.DXA},borders:bs,margins:{top:80,bottom:80,left:120,right:120},verticalAlign:D.VerticalAlign.CENTER,...(ri%2?{}:{shading:{type:D.ShadingType.CLEAR,fill:ri?'FDF4EC':COLOR,color:'auto'}}),children:[new D.Paragraph({keepNext:ri<x.rows.length-1,children:c.map(q=>run(q,{bold:!ri,size:22,code:19,color:ri?undefined:'FFFFFF'}))})]}))}))}));
  body.push(new D.Paragraph({spacing:{after:0,line:200},children:[]}));
 }else if(x.k==='img'){
  body.push(new D.Paragraph({alignment:A.CENTER,keepNext:true,spacing:{before:120,after:80},children:[png(x.f||'arquitectura.png',x.an||555)]}));
 }else if(x.k==='Code'){
  const L=x.r.map(r=>r.t).join('').split('\n');
  body.push(new D.Table({width:{size:9360,type:D.WidthType.DXA},columnWidths:[9360],rows:[new D.TableRow({cantSplit:true,children:[new D.TableCell({width:{size:9360,type:D.WidthType.DXA},borders:bs,margins:{top:110,bottom:110,left:140,right:100},shading:{type:D.ShadingType.CLEAR,fill:'F7F7F7',color:'auto'},children:L.map(l=>new D.Paragraph({children:[new D.TextRun({text:l||' ',font:'Courier New',size:17})]}))})]})]}));
  body.push(new D.Paragraph({spacing:{after:0,line:200},children:[]}));
 }else if(C[i-1]&&C[i-1].k==='img'){
  body.push(new D.Paragraph({alignment:A.CENTER,spacing:{after:200},children:[new D.TextRun({text:x.r.map(r=>r.t).join(''),size:22,italics:true})]}));
 }else{
  const nx=C[i+1];body.push(new D.Paragraph({spacing:{after:140,line:276},keepNext:!!nx&&!x.r[0].t.startsWith('Una sola base')&&['tbl','decimal','bullet','Code'].includes(nx.k),children:x.r.map(r=>run(r))}));
 }
 last=x.n||null;
});
const H=(s,b,a)=>({run:{font:F,size:s,bold:true,color:COLOR},paragraph:{spacing:{before:b,after:a},keepNext:true}});
const page={size:{width:12240,height:15840},margin:{top:1440,bottom:1440,left:1440,right:1440}};
const lv=(format,text)=>[{level:0,format,text,alignment:A.LEFT,style:{paragraph:{indent:{left:640,hanging:340}}}}];
const tl=(id,l)=>({id,name:id==='TOC1'?'toc 1':'toc 2',basedOn:'Normal',next:'Normal',paragraph:{indent:{left:l},spacing:{after:110},tabStops:[{type:D.TabStopType.RIGHT,position:9350,leader:D.LeaderType.DOT}]}});
const doc=new D.Document({creator:'Silva Castro Francisco Javier',title:'Proyecto Final RapidMex',
 styles:{default:{document:{run:{font:F,size:24}},heading1:{run:{font:F,size:32,bold:true,color:COLOR},paragraph:{spacing:{before:400,after:180},keepNext:true}},heading2:H(26,260,110)},paragraphStyles:[tl('TOC1',0),tl('TOC2',360)]},
 numbering:{config:[{reference:'decimal',levels:lv(D.LevelFormat.DECIMAL,'%1.')},{reference:'bullet',levels:lv(D.LevelFormat.BULLET,'•')}]},
 sections:[
  {properties:{page},children:cover},
  {properties:{page,type:D.SectionType.NEXT_PAGE},
   headers:{default:new D.Header({children:[new D.Paragraph({tabStops:[{type:D.TabStopType.RIGHT,position:9350}],spacing:{after:0},children:[new D.TextRun({text:'Proyecto Final “RapidMex”\tBases de Datos NoSQL',size:18,color:'595959'})]})]})},
   footers:{default:new D.Footer({children:[new D.Paragraph({alignment:A.CENTER,children:[new D.TextRun({children:[D.PageNumber.CURRENT],size:20})]})]})},
   children:[new D.Paragraph({spacing:{after:260},children:[new D.TextRun({text:'Índice',bold:true,size:32,color:COLOR})]}),
    new D.TableOfContents('Índice',{hyperlink:true,headingStyleRange:'1-2',cachedEntries:toc}),
    new D.Paragraph({children:[new D.PageBreak()]}),...body]}]});
fs.writeFileSync(here('titulos.json'),JSON.stringify(toc.map(t=>t.title)));
const JSZip=require('jszip');
D.Packer.toBuffer(doc).then(async b=>{const z=await JSZip.loadAsync(b),f='word/document.xml';
 z.file(f,(await z.file(f).async('string')).replace(/w:val="right" w:pos="90[12]\d"/g,'w:val="right" w:pos="9350"'));
 fs.writeFileSync(process.argv[2],await z.generateAsync({type:'nodebuffer',compression:'DEFLATE'}));});
