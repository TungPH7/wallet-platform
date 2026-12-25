// Test HTTP server on a free loopback port. Answers with the Host header it received.
import { createServer } from 'node:http';
import { writeFileSync } from 'node:fs';

const server = createServer((request, response) => response.end(`host=${request.headers.host}`));
// IPv4 loopback only, the same address the Compose slice publishes its ports on.
server.listen(0, '127.0.0.1', () => writeFileSync(process.argv[2], String(server.address().port)));
