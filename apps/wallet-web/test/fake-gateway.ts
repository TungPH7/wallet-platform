import { createServer, type IncomingHttpHeaders, type Server } from 'node:http';
import type { AddressInfo } from 'node:net';
import { text } from 'node:stream/consumers';

export interface GatewayRequest {
  method: string;
  path: string;
  headers: IncomingHttpHeaders;
  body: string;
}

const DEFAULT_ANSWER = { status: 200, body: { answer: 'gateway' } };

export interface GatewayAnswer {
  status: number;
  /** Sent as JSON; a string is sent as it is. */
  body?: unknown;
  headers?: Record<string, string>;
}

/** What an error answer of the platform looks like. */
export const problem = (status: number, code: string): GatewayAnswer => ({
  status,
  body: { type: 'about:blank', title: 'raw title', status, detail: 'raw detail', code },
  headers: { 'Content-Type': 'application/problem+json' },
});

/** Records every request and answers 200 with a small JSON document, unless a test says otherwise. */
export class FakeGateway {
  readonly requests: GatewayRequest[] = [];
  /** How long it waits before it answers. */
  delayMs = 0;
  /** Chooses the answer to a request; 'hang up' closes the connection without one. */
  answer: (request: GatewayRequest) => GatewayAnswer | 'hang up' = () => DEFAULT_ANSWER;

  private constructor(
    private readonly server: Server,
    readonly origin: string,
  ) {}

  static async start(): Promise<FakeGateway> {
    const server = createServer(async (request, response) => {
      const { method = '', url: path = '', headers } = request;
      const received = { method, path, headers, body: await text(request) };
      gateway.requests.push(received);
      const answer = gateway.answer(received);
      if (answer === 'hang up') return void request.socket.destroy();
      const body = typeof answer.body === 'string' ? answer.body : JSON.stringify(answer.body);
      setTimeout(
        () => response.writeHead(answer.status, { 'Content-Type': 'application/json', ...answer.headers }).end(body),
        gateway.delayMs,
      );
    });
    await new Promise<void>((resolve) => server.listen(0, '127.0.0.1', resolve));
    const gateway = new FakeGateway(server, `http://127.0.0.1:${(server.address() as AddressInfo).port}`);
    return gateway;
  }

  async stop(): Promise<void> {
    this.server.closeAllConnections();
    await new Promise((resolve) => this.server.close(resolve));
  }
}
