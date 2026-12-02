const fs=require('node:fs'), path=require('node:path'), crypto=require('node:crypto'), assert=require('node:assert/strict');
const read=p=>fs.readFileSync(path.join(__dirname,p),'utf8');
const data={};
for(const name of ['train','validation','test']) {
  const text=read(`particiones/${name}.arff`);
  const rows=text.split(/@data\s*\n/i)[1].trim().split(/\r?\n/).map(l=>l.split(','));
  data[name]={rows,users:new Set(rows.map(r=>r[0])),simulations:new Set(rows.map(r=>r[8])),records:new Set(rows.map(r=>JSON.stringify(r)))};
  assert.equal(data[name].simulations.size,rows.length);
  assert.equal(data[name].records.size,rows.length);
}
const overlaps=[];
for(const [a,b] of [['train','validation'],['train','test'],['validation','test']]) {
  for(const field of ['users','simulations','records']) {
    const count=[...data[a][field]].filter(v=>data[b][field].has(v)).length;
    assert.equal(count,0,`${a}/${b}/${field}`); overlaps.push({a,b,field,count});
  }
}
assert.equal(Object.values(data).reduce((n,d)=>n+d.rows.length,0),96667);
const labels=['Apto','Bloqueo_Cognitivo','Exceso_Confianza'];
const predictions=read('evaluacion/predicciones_test.csv').trim().split(/\r?\n/).slice(1).map(l=>l.split(','));
assert.equal(predictions.length,data.test.rows.length);
const matrix=labels.map(()=>[0,0,0]);
predictions.forEach((r,i)=>{
  const source=data.test.rows[i];
  assert.equal(r[0],source[0].replaceAll("'",''));assert.equal(r[1],source[8].replaceAll("'",''));assert.equal(r[2],source[17]);
  const probabilities=r.slice(4).map(Number);
  assert(probabilities.every(p=>Number.isFinite(p)&&p>=0&&p<=1));
  assert(Math.abs(probabilities.reduce((a,b)=>a+b,0)-1)<1e-10);
  assert.equal(r[3],labels[probabilities.indexOf(Math.max(...probabilities))]);
  matrix[labels.indexOf(r[2])][labels.indexOf(r[3])]++;
});
const metrics=labels.map((label,i)=>{
  const recall=matrix[i][i]/matrix[i].reduce((a,b)=>a+b,0);
  const precision=matrix[i][i]/matrix.reduce((n,row)=>n+row[i],0);
  return {label,precision,recall,f1:2*precision*recall/(precision+recall)};
});
const accuracy=matrix.reduce((n,r,i)=>n+r[i],0)/predictions.length;
const summary=JSON.parse(read('evaluacion/resumen.json'));
assert(Math.abs(accuracy-summary.exactitud_test)<1e-12);
assert(Math.abs(metrics.reduce((s,m)=>s+m.f1,0)/3-summary.macro_f1_test)<1e-12);
const sourceDir=path.resolve(__dirname,'../../dataset_edm');
const inventory=JSON.parse(read('auditoria.json'));
for(const file of inventory.files) assert.equal(crypto.createHash('sha256').update(fs.readFileSync(path.join(sourceDir,file.name))).digest('hex'),file.sha256,'Fuente modificada: '+file.name);
const hashes={};
for(const file of ['evaluacion/perfil_aprendiz.model','EntrenarAgentes.java','preparar.cjs','evaluacion/cabecera.arff'])
  hashes[file]=crypto.createHash('sha256').update(fs.readFileSync(path.join(__dirname,file))).digest('hex');
const result={passed:true,overlaps,labels,confusion_matrix:matrix,metrics,accuracy,originals_unchanged:true,hashes};
fs.writeFileSync(path.join(__dirname,'verificacion.json'),JSON.stringify(result,null,2)+'\n');
console.log(JSON.stringify(result,null,2));
