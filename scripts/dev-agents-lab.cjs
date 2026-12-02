/* Demo explícita, solo loopback: identidad ficticia y agentes Java reales sobre PostgreSQL de pruebas. */
const http = require('node:http');
const crypto = require('node:crypto');
const { spawn } = require('node:child_process');
const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname, '..');
if (!process.env.SQ_LAB_TEST_PASSWORD) throw new Error('Usa scripts/dev-agents-lab.ps1');
const token = crypto.randomBytes(32).toString('hex'), service = crypto.randomBytes(32).toString('hex');
const password = crypto.randomBytes(9).toString('base64url');
const user = { id: 'synthetic-lab-manager', name: 'Gestor sintético', email: 'demo@stockquest.test', document: 'SINTETICO', company: 'Laboratorio sintético', phone: null, role: 'GESTOR_PEDAGOGICO', active: true, createdAt: new Date().toISOString() };
const children = [];
let stopping = false;
function stop() { if (stopping) return; stopping = true; for (const c of children) c.kill(); identity.close(); }
const identity = http.createServer(async (req, res) => {
  res.setHeader('Content-Type', 'application/json');
  if (req.url === '/api/auth/login' && req.method === 'POST') {
    let raw = ''; for await (const chunk of req) { raw += chunk; if (raw.length > 4096) { res.writeHead(413).end(); return; } }
    let body; try { body = JSON.parse(raw); } catch { res.writeHead(400).end('{}'); return; }
    if (body.email === user.email && body.password === password) res.end(JSON.stringify({ user, token }));
    else res.writeHead(401).end(JSON.stringify({ message: 'Usa las credenciales sintéticas mostradas en la terminal.' }));
    return;
  }
  if (req.headers.authorization !== `Bearer ${token}`) { res.writeHead(401).end('{}'); return; }
  if (req.url === '/api/auth/me') res.end(JSON.stringify(user));
  else if (req.url === '/api/auth/logout') res.writeHead(204).end();
  else res.writeHead(404).end('{}');
});
identity.on('error', () => { console.error('No se pudo abrir el puerto de identidad sintética 15330.'); stop(); process.exitCode = 1; });
function launch(name, executable, args, env, cwd = root) {
  const dir = path.join(root, '.stockquest-local', 'agents-demo'); fs.mkdirSync(dir, { recursive: true });
  const log = fs.openSync(path.join(dir, `${name}.log`), 'w');
  const child = spawn(executable, args, { cwd, env: { ...process.env, ...env }, windowsHide: true, stdio: ['ignore', log, log] });
  fs.closeSync(log); children.push(child);
  child.on('error', () => { console.error(`${name}: no se pudo iniciar. Revisa .stockquest-local/agents-demo.`); stop(); process.exitCode = 1; });
  child.on('exit', code => { if (!stopping) { console.error(`${name} terminó (${code}). Revisa su registro.`); stop(); process.exitCode = 1; } });
}
identity.listen(15330, '127.0.0.1', () => {
  const javaHome = process.env.JAVA_HOME || 'C:/Program Files/Java/jdk-21.0.11';
  const runtimeDir = path.join(root, '.stockquest-local', 'agents-demo');
  fs.mkdirSync(runtimeDir, { recursive: true });
  const runtimeJar = path.join(runtimeDir, 'learning-runtime.jar');
  fs.copyFileSync(path.join(root, 'services/aprendizaje-evaluacion/target/aprendizaje-evaluacion-0.1.0-SNAPSHOT.jar'), runtimeJar);
  launch('learning', path.join(javaHome, 'bin/java.exe'), ['-jar', runtimeJar], {
    LEARNING_PORT: '15320', LEARNING_BIND_ADDRESS: '127.0.0.1', LEARNING_JDBC_URL: 'jdbc:postgresql://127.0.0.1:55432/stockquest_test_learning', LEARNING_DB_USER: 'stockquest_test', LEARNING_DB_PASSWORD: process.env.SQ_LAB_TEST_PASSWORD,
    IDENTITY_ME_URL: 'http://127.0.0.1:15330/api/auth/me', LEARNING_SERVICE_TOKEN: service, SIMULATION_EVENT_TOKEN: service, SIMULATION_SERVICE_TOKEN: service, LEARNING_TELEGRAM_ENABLED: 'false', LEARNING_PROGRESS_ENABLED: 'false'
  });
  launch('gateway', process.execPath, [path.join(root, 'gateway/dist/server.js')], { PORT: '15300', HOST: '127.0.0.1', FRONTEND_URL: 'http://127.0.0.1:5184', PEOPLE_SERVICE_URL: 'http://127.0.0.1:15330', LEARNING_SERVICE_URL: 'http://127.0.0.1:15320', SIMULATION_SERVICE_URL: 'http://127.0.0.1:15310', LEARNING_SERVICE_TOKEN: service, SIMULATION_SERVICE_TOKEN: service });
  launch('web', process.execPath, [path.join(root, 'node_modules/vite/bin/vite.js'), '--host', '127.0.0.1', '--port', '5184', '--strictPort'], { SQ_API_PROXY_TARGET: 'http://127.0.0.1:15300' }, path.join(root, 'frontend'));
  console.log('DEMO SINTÉTICA LOCAL: http://127.0.0.1:5184/agentes');
  console.log(`Usuario: ${user.email}\nContraseña temporal de demostración: ${password}`);
  console.log('Espera a que Java inicie. Ctrl+C detiene los tres procesos. Telegram permanece desactivado.');
});
for (const signal of ['SIGINT', 'SIGTERM']) process.on(signal, stop);
