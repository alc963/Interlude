import { execFileSync, spawn, spawnSync } from 'node:child_process';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { setTimeout as delay } from 'node:timers/promises';

const frontend_dir = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const backend_dir = path.resolve(frontend_dir, '..', 'backend');
const backend_port = process.env.E2E_BACKEND_PORT ?? '8082';
const browser_url = 'http://127.0.0.1:8081';
const backend_url = `http://127.0.0.1:${backend_port}`;

function start(command, args, options) {
  const is_batch_file = process.platform === 'win32' && command.toLowerCase().endsWith('.cmd');
  return spawn(command, args, { ...options, stdio: 'inherit', shell: is_batch_file });
}

function run(command, args, options) {
  return new Promise((resolve, reject) => {
    const child = start(command, args, options);
    child.once('error', reject);
    child.once('exit', (code) => {
      if (code === 0) resolve();
      else reject(new Error(`${command} exited with code ${code}`));
    });
  });
}

async function wait_for_server(url, child) {
  const end = Date.now() + 120_000;
  while (Date.now() < end) {
    if (child.exitCode !== null) throw new Error(`Server exited before becoming ready: ${url}`);
    try {
      const response = await fetch(url);
      if (response.ok) return;
    } catch {
      // The server is still starting.
    }
    await delay(500);
  }
  throw new Error(`Timed out waiting for ${url}`);
}

async function wait_for_database(container_id) {
  const end = Date.now() + 60_000;
  while (Date.now() < end) {
    const result = spawnSync('docker', [
      'exec', container_id, 'pg_isready', '-h', '127.0.0.1', '-U', 'interlude', '-d', 'interlude_e2e',
    ], { stdio: 'ignore' });
    if (result.status === 0) return;
    await delay(500);
  }
  throw new Error('Timed out waiting for the acceptance-test PostgreSQL container.');
}

async function stop(child) {
  if (!child || !child.pid) return;
  if (process.platform === 'win32') {
    if (child.exitCode === null) {
      child.kill();
      await Promise.race([new Promise((resolve) => child.once('exit', resolve)), delay(5000)]);
    }

    const kill_command = `
        try {
          $process_ids = New-Object 'System.Collections.Generic.List[int]'
          $process_ids.Add(${child.pid})
          for ($index = 0; $index -lt $process_ids.Count; $index++) {
            $children = Get-CimInstance Win32_Process -Filter "ParentProcessId = $($process_ids[$index])"
            foreach ($process in $children) {
              if (-not $process_ids.Contains([int]$process.ProcessId)) {
                $process_ids.Add([int]$process.ProcessId)
              }
            }
          }
          for ($index = $process_ids.Count - 1; $index -ge 0; $index--) {
            $process_id = $process_ids[$index]
            if (Get-Process -Id $process_id -ErrorAction SilentlyContinue) {
              Stop-Process -Id $process_id -Force -ErrorAction Stop
            }
          }
          for ($attempt = 0; $attempt -lt 20; $attempt++) {
            $running = @($process_ids | Where-Object { Get-Process -Id $_ -ErrorAction SilentlyContinue })
            if ($running.Count -eq 0) { exit 0 }
            Start-Sleep -Milliseconds 250
          }
          exit 1
        } catch {
          exit 1
        }`;
    const result = spawnSync('powershell.exe', [
      '-NoProfile', '-NonInteractive', '-Command', kill_command,
    ], { stdio: 'ignore' });
    if (result.error) throw result.error;
    if (result.status !== 0) throw new Error(`Could not stop process tree ${child.pid}.`);
    return;
  }

  if (child.exitCode !== null) return;
  child.kill();
  await Promise.race([new Promise((resolve) => child.once('exit', resolve)), delay(5000)]);
  if (child.exitCode === null) {
    child.kill('SIGKILL');
    await Promise.race([new Promise((resolve) => child.once('exit', resolve)), delay(5000)]);
  }
  if (child.exitCode === null) throw new Error(`Process ${child.pid} did not stop.`);
}

let database_container_id;
let backend;
let frontend;

try {
  database_container_id = execFileSync('docker', [
    'run', '--rm', '--detach',
    '--name', `interlude-e2e-${process.pid}-${Date.now()}`,
    '--env', 'POSTGRES_DB=interlude_e2e',
    '--env', 'POSTGRES_USER=interlude',
    '--env', 'POSTGRES_PASSWORD=interlude',
    '--publish', '127.0.0.1::5432',
    'postgres:16',
  ], { encoding: 'utf8' }).trim();
  await wait_for_database(database_container_id);
  const database_port = execFileSync('docker', [
    'port', database_container_id, '5432/tcp',
  ], { encoding: 'utf8' }).trim().split(/\r?\n/)[0].split(':').pop();
  if (!database_port || !/^\d+$/.test(database_port)) {
    throw new Error('Could not determine the mapped PostgreSQL port for acceptance testing.');
  }

  const environment = {
    ...process.env,
    DB_HOST: '127.0.0.1',
    DB_PORT: database_port,
    POSTGRES_DB: 'interlude_e2e',
    POSTGRES_USER: 'interlude',
    POSTGRES_PASSWORD: 'interlude',
    SERVER_PORT: backend_port,
    SECRET_KEY: 'e2e-test-secret-key-that-is-at-least-32-bytes-long',
    SPOTIFY_CLIENT_ID: 'e2e-client',
    SPOTIFY_CLIENT_SECRET: 'e2e-client-secret',
    SPOTIFY_REDIRECT_URI: `${backend_url}/auth/spotify/callback`,
    FRONTEND_URL: browser_url,
    SENTRY_DSN: '',
    OTEL_LOGS_EXPORTER: 'none',
    OTEL_TRACES_EXPORTER: 'none',
    OTEL_METRICS_EXPORTER: 'none',
    E2E_DATABASE_URL: `postgres://interlude:interlude@127.0.0.1:${database_port}/interlude_e2e`,
    E2E_BASE_URL: browser_url,
    E2E_API_BASE_URL: backend_url,
  };

  const maven = process.platform === 'win32' ? 'mvnw.cmd' : './mvnw';
  await run(maven, ['-q', '-Dmaven.test.skip=true', 'package'], {
    cwd: backend_dir,
    env: environment,
  });

  backend = start('java', ['-jar', path.join(backend_dir, 'target', 'interlude-0.0.1-SNAPSHOT.jar')], {
    cwd: backend_dir,
    env: environment,
  });
  await wait_for_server(`${backend_url}/auth/username-check?username=e2e-ready`, backend);

  frontend = start(process.execPath, [
    path.join(frontend_dir, 'node_modules', 'vite', 'bin', 'vite.js'),
    '--host', '127.0.0.1', '--port', '8081', '--strictPort',
  ], {
    cwd: frontend_dir,
    env: environment,
  });
  await wait_for_server(browser_url, frontend);

  await run(process.execPath, [
    path.join(frontend_dir, 'node_modules', '@playwright', 'test', 'cli.js'),
    'test',
    '--config=e2e/playwright.config.js',
    ...process.argv.slice(2),
  ], {
    cwd: frontend_dir,
    env: environment,
  });
} finally {
  try {
    await stop(frontend);
  } finally {
    try {
      await stop(backend);
    } finally {
      if (database_container_id) execFileSync('docker', ['stop', database_container_id], { stdio: 'inherit' });
    }
  }
}
