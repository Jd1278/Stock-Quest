// Exporta tres entradas válidas y sus resultados de referencia ya calculados.
const fs=require('node:fs'),path=require('node:path');
const rows=fs.readFileSync(path.join(__dirname,'particiones/test.arff'),'utf8').split('@data\n')[1].trim().split('\n').map(l=>l.split(','));
const predictions=fs.readFileSync(path.join(__dirname,'evaluacion/predicciones_test.csv'),'utf8').trim().split(/\r?\n/).slice(1).map(l=>l.split(','));
const found=new Map();
for(let i=0;i<rows.length;i++) {
 const r=rows[i];
 if(r.includes('?')||+r[4]<0||+r[4]>100||+r[9]>1200||+r[10]>180||+r[13]<0)continue;
 if(!found.has(r[17]))found.set(r[17],[...r.slice(1,8),...r.slice(9,17),...predictions[i].slice(4)].join(','));
 if(found.size===3)break;
}
if(found.size!==3)throw Error('Faltan clases');
const target=path.resolve(__dirname,'../../services/aprendizaje-evaluacion/src/test/resources/perfiles');
fs.mkdirSync(target,{recursive:true});fs.writeFileSync(path.join(target,'casos.csv'),[...found.values()].join('\n')+'\n');
