const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const out = path.join(__dirname, 'particiones');
fs.mkdirSync(out, {recursive: true});
const source = fs.readFileSync(path.resolve(__dirname, '../../dataset_edm/stockquest_edm_100000.csv'), 'utf8');
const lines = source.trim().split(/\r?\n/);
const header = lines.shift().split(',');
// El CSV fuente actual no contiene comas ni saltos de línea entrecomillados.
if (source.includes('"')) throw Error('CSV entrecomillado no admitido por este preparador específico');
const rows = lines.map(l => l.split(','));
if (header.length !== 18 || rows.some(r => r.length !== 18)) throw Error('Esquema inesperado');
const seed = 'stockquest-agentes-20261130-v1';
const digest = value => crypto.createHash('sha256').update(value).digest('hex');
const users = [...new Set(rows.map(r => r[0]))].sort((a,b) => digest(seed+a).localeCompare(digest(seed+b)));
if (users.length !== 5000) throw Error('Revisar tamaños del protocolo: población distinta de 5000');
const group = new Map(users.map((u,i) => [u, i < 3000 ? 'train' : i < 4000 ? 'validation' : 'test']));
const classes = ['Apto','Bloqueo_Cognitivo','Exceso_Confianza'];
const nominal = {1:['Principiante','Intermedio','Avanzado'],16:['Bajo','Medio','Alto'],17:classes};
const schema = header.map((h,i) => `@attribute ${h} ${i === 0 || i === 8 ? 'string' : nominal[i] ? '{'+nominal[i].join(',')+'}' : 'numeric'}`).join('\n');
const outputs = {train:[],validation:[],test:[]};
const seen = new Set(), simOwners = new Map();
const manifest = ['fila_csv,user_id,simulacion_id,particion,accion'];
let duplicates = 0, invalidText = 0;
for (let n = 0; n < rows.length; n++) {
  const row = rows[n], partition = group.get(row[0]);
  const key = JSON.stringify(row);
  if (seen.has(key)) { duplicates++; manifest.push([n+2,row[0],row[8],partition,'duplicado_excluido'].join(',')); continue; }
  seen.add(key);
  if (simOwners.has(row[8])) throw Error('Simulación repetida con contenido diferente');
  simOwners.set(row[8], partition);
  manifest.push([n+2,row[0],row[8],partition,'incluida'].join(','));
  const parsed = row.map((v,i) => {
    if (i === 0 || i === 8) {
      if (!/^[a-zA-Z0-9_]+$/.test(v)) throw Error('ID no admitido');
      return `'${v}'`;
    }
    if (nominal[i]) { if (!nominal[i].includes(v)) throw Error('Nominal inesperado'); return v; }
    if (v === '' || v === '?') return '?';
    if (!Number.isFinite(Number(v))) {
      if (i !== 4 || v !== 'ERROR_TIPO') throw Error('Texto numérico inesperado');
      invalidText++; return '?';
    }
    return String(Number(v));
  });
  outputs[partition].push(parsed);
}
const summary = {seed, source_sha256: digest(source), deduplicated: duplicates, invalid_score_text_to_missing:invalidText, partitions:{}};
for (const [partition,data] of Object.entries(outputs)) {
  const file = `@relation stockquest_agentes_${partition}\n\n${schema}\n\n@data\n${data.map(r=>r.join(',')).join('\n')}\n`;
  fs.writeFileSync(path.join(out, partition+'.arff'), file);
  const counts = Object.fromEntries(classes.map(c=>[c,data.filter(r=>r[17]===c).length]));
  if (Object.values(counts).some(n=>n===0)) throw Error('Falta una clase');
  summary.partitions[partition] = {rows:data.length, users:users.filter(u=>group.get(u)===partition).length, classes:counts, sha256:digest(file)};
}
summary.overlap = {users:0, simulations:0, rows:0};
// La pertenencia única por usuario y simulación se comprueba antes de exportar.
fs.writeFileSync(path.join(out,'manifiesto.csv'),manifest.join('\n')+'\n');
fs.writeFileSync(path.join(out,'resumen.json'),JSON.stringify(summary,null,2)+'\n');
console.log(JSON.stringify(summary,null,2));
