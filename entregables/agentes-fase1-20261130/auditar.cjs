// Auditoría de inventario y particiones; no entrena ni modifica fuentes.
const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const root = path.resolve(__dirname, '../..');
const dir = path.join(root, 'dataset_edm');
function cells(line, quote = '"') {
  const result = []; let value = '', quoted = false;
  for (let i = 0; i < line.length; i++) {
    const c = line[i];
    if (c === quote) {
      if (quoted && line[i + 1] === quote) { value += c; i++; }
      else quoted = !quoted;
    } else if (c === ',' && !quoted) { result.push(value); value = ''; }
    else value += c;
  }
  if (quoted) throw Error('Comillas sin cerrar');
  result.push(value); return result;
}
function read(name, arff = false) {
  const lines = fs.readFileSync(path.join(dir, name), 'utf8').replace(/^\uFEFF/, '').split(/\r?\n/);
  let attrs, start, relation;
  if (arff) {
    start = lines.findIndex(l => /^@data\s*$/i.test(l)) + 1;
    if (!start) throw Error('Falta @data');
    attrs = lines.slice(0, start).filter(l => /^@attribute /i.test(l)).map(l => {
      const match = l.match(/^@attribute\s+(\S+)\s+(.+)$/i);
      if (!match) throw Error('Cabecera no admitida');
      return {name: match[1], type: match[2]};
    });
    relation = lines.find(l => /^@relation /i.test(l));
  } else { attrs = cells(lines[0]).map(name => ({name})); start = 1; }
  const rows = lines.slice(start).filter(l => l.trim() && !l.startsWith('%')).map(l => cells(l, arff ? "'" : '"'));
  if (rows.some(r => r.length !== attrs.length)) throw Error('Ancho de fila inesperado');
  return {attrs, rows, relation};
}
const raw = read('stockquest_edm_100000.csv');
const train = read('train_80.arff', true), test = read('test_20.arff', true);
const index = (data, name) => data.attrs.findIndex(a => a.name === name);
const values = (data, name) => new Set(data.rows.map(r => r[index(data, name)]));
const intersection = (a, b) => [...a].filter(v => b.has(v)).length;
const canonical = row => JSON.stringify(row.map(v => v !== '' && Number.isFinite(Number(v)) ? Number(v) : v));
const trainRows = new Set(train.rows.map(canonical));
const overlap = test.rows.filter(r => trainRows.has(canonical(r))).length;
const counts = data => data.rows.reduce((a, r) => { const c = r[index(data, 'clase_perfil_aprendiz')]; a[c] = (a[c] || 0) + 1; return a; }, {});
const previous = JSON.parse(fs.readFileSync(path.join(dir, 'auditoria_matematica/resumen.json'), 'utf8'));
const names = ['stockquest_edm_100000.csv', 'train_80.arff', 'test_20.arff', 'j48_resultados.txt', 'j48.model', 'auditoria_NO_ENTRENAR.csv'];
const files = names.map(name => {
  const bytes = fs.readFileSync(path.join(dir, name));
  const sha256 = crypto.createHash('sha256').update(bytes).digest('hex');
  const normalizedHash = name.endsWith('.model') ? null : crypto.createHash('sha256').update(bytes.toString('utf8').replace(/\r\n/g, '\n')).digest('hex');
  return {name, bytes: bytes.length, sha256, matches_previous_audit: previous.sha256[name] ? previous.sha256[name] === sha256 : null,
    matches_previous_after_lf_normalization: previous.sha256[name] ? previous.sha256[name] === normalizedHash : null};
});
const log = fs.readFileSync(path.join(dir, 'j48_resultados.txt'), 'utf8');
const result = {
  date: '2026-11-30', scope: 'Inventario, calidad básica, esquema y particiones; sin reentrenamiento ni deserialización del modelo',
  files, raw: {rows: raw.rows.length, users: values(raw, 'user_id').size, classes: counts(raw),
    duplicate_rows: raw.rows.length - new Set(raw.rows.map(canonical)).size,
    rows_with_missing: raw.rows.filter(r => r.some(v => v === '' || v === '?')).length},
  partition: {train_rows: train.rows.length, test_rows: test.rows.length, overlapping_test_rows: overlap,
    test_subset_of_train: overlap === test.rows.length,
    shared_users: intersection(values(train, 'user_id'), values(test, 'user_id')),
    shared_simulations: intersection(values(train, 'simulacion_id'), values(test, 'simulacion_id')),
    same_schema: JSON.stringify(train.attrs) === JSON.stringify(test.attrs),
    train_classes: counts(train), test_classes: counts(test)},
  schema: train.attrs.map(a => ({name: a.name, type: a.type.length > 150 ? 'nominal (dominio extenso)' : a.type})),
  relations: {train: train.relation, test: test.relation},
  logged_evaluation: log.match(/^Test mode:\s*(.+)$/m)?.[1]?.trim(),
  model_status: 'Archivo presente y hash registrado; compatibilidad, contenido y procedencia no verificados por ejecución',
  ready_for_independent_evaluation: overlap === 0
};
fs.writeFileSync(path.join(__dirname, 'auditoria.json'), JSON.stringify(result, null, 2) + '\n');
console.log(JSON.stringify({raw: result.raw, partition: result.partition, files: result.files, logged_evaluation: result.logged_evaluation}, null, 2));
if (process.argv.includes('--strict') && overlap > 0) process.exitCode = 2;
