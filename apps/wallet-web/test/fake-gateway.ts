import { createServer, type IncomingHttpHeaders, type Server } from 'node:http';
import type { AddressInfo } from 'node:net';
import { text } from 'node:stream/consumers';

export interface GatewayRequest {
  method: string;
  path: string;
  headers: IncomingHttpHeaders;
  body: string;
}

/** Records every request and answers 200 with a small JSON document. */
export class FakeGateway {
  readonly requests: GatewayRequest[] = [];
  /** How long it waits before it answers. */
  delayMs = 0;

  private constructor(
    private readonly server: Server,
    readonly origin: string,
  ) {}

  static async start(): Promise<FakeGateway> {
    const server = createServer(async (request, response) => {
      const { method = '', url: path = '', headers } = request;
      gateway.requests.push({ method, path, headers, body: await text(request) });
      setTimeout(
        () => response.writeHead(200, { 'Content-Type': 'application/json' }).end('{"answer":"gateway"}'),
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
