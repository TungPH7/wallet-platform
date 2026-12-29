import { type ChildProcess, spawn } from 'node:child_process';
import { request as httpRequest } from 'node:http';
import { createServer, type AddressInfo } from 'node:net';
import { text } from 'node:stream/consumers';
import { fileURLToPath } from 'node:url';

const PROJECT = fileURLToPath(new URL('..', import.meta.url));
const NEXT = fileURLToPath(new URL('../node_modules/next/dist/bin/next', import.meta.url));
const START_TIMEOUT_MS = 60_000;

export interface Answer {
  status: number;
  location: string | undefined;
  contentType: string;
  setCookies: string[];
  body: string;
  /** Everything the browser receives: each header and the body. */
  raw: string;
}

export interface RequestOptions {
  method?: string;
  headers?: Record<string, string>;
  body?: string;
}

async function freePort(): Promise<number> {
  const server = createServer();
  await new Promise<void>((resolve) => server.listen(0, '127.0.0.1', resolve));
  const { port } = server.address() as AddressInfo;
  await new Promise((resolve) => server.close(resolve));
  return port;
}

/** Starts the program that the script build has made, the way the container does. */
function run(variables: Record<string, string>, port: number): { child: ChildProcess; output: () => string } {
  let output = '';
  const child = spawn(process.execPath, [NEXT, 'start', '--hostname', 'localhost', '--port', String(port)], {
    cwd: PROJECT,
    env: {
      PATH: process.env.PATH,
      SystemRoot: process.env.SystemRoot, // Windows opens no socket without it
      NODE_ENV: 'production',
      NEXT_TELEMETRY_DISABLED: '1',
      ...variables,
    },
    stdio: ['ignore', 'pipe', 'pipe'],
  });
  for (const stream of [child.stdout, child.stderr]) {
    stream?.on('data', (chunk: Buffer) => (output += chunk.toString()));
  }
  return { child, output: () => output };
}

/** Runs the application until it ends by itself. */
export async function runToExit(
  variables: Record<string, string>,
): Promise<{ exitCode: number | null; output: string }> {
  const { child, output } = run(variables, await freePort());
  const timer = setTimeout(() => child.kill(), START_TIMEOUT_MS);
  const exitCode = await new Promise<number | null>((resolve) => child.once('close', resolve));
  clearTimeout(timer);
  return { exitCode, output: output() };
}

/** The built application in a process of its own. A request chooses its Host, as no DNS name leads here. */
export class WebApp {
  private constructor(
    private readonly child: ChildProcess,
    private readonly port: number,
    readonly output: () => string,
  ) {}

  static async start(variables: Record<string, string>): Promise<WebApp> {
    const port = await freePort();
    const { child, output } = run(variables, port);
    const app = new WebApp(child, port, output);
    const deadline = Date.now() + START_TIMEOUT_MS;
    for (;;) {
      if (child.exitCode !== null || Date.now() > deadline) {
        child.kill();
        throw new Error(`the application did not start:\n${output()}`);
      }
      const ready = await app.request('localhost', '/health/live').catch(() => undefined);
      if (ready) return app;
      await new Promise((resolve) => setTimeout(resolve, 100));
    }
  }

  request(host: string, path: string, { method = 'GET', headers = {}, body }: RequestOptions = {}): Promise<Answer> {
    return new Promise((resolve, reject) => {
      const outgoing = httpRequest(
        { host: 'localhost', port: this.port, path, method, headers: { ...headers, Host: host }, agent: false },
        (response) => {
          text(response).then(
            (content) =>
              resolve({
                status: response.statusCode ?? 0,
                location: response.headers.location,
                contentType: response.headers['content-type'] ?? '',
                setCookies: response.headers['set-cookie'] ?? [],
                body: content,
                raw: [...response.rawHeaders, content].join('\n'),
              }),
            reject,
          );
        },
      );
      outgoing.on('error', reject).end(body);
    });
  }

  async stop(): Promise<void> {
    const closed = new Promise((resolve) => this.child.once('close', resolve));
    this.child.kill();
    await closed;
  }
}

/** The Cookie header that a browser would send after these answers. A cookie that was removed is left out. */
export function cookieHeader(...answers: Answer[]): string {
  const jar = new Map<string, string>();
  for (const cookie of answers.flatMap(({ setCookies }) => setCookies)) {
    const [pair = ''] = cookie.split(';');
    const [name = '', ...value] = pair.split('=');
    if (/;\s*max-age=0\b/i.test(cookie)) jar.delete(name);
    else jar.set(name, value.join('='));
  }
  return [...jar].map(([name, value]) => `${name}=${value}`).join('; ');
}
