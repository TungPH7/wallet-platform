import { readFileSync } from 'node:fs';
import { repositoryPath } from './repository';

const VERSIONS_FILE = 'deploy/versions.env';

/** The image reference `<name>:<tag>@<digest>` that deploy/versions.env gives to the variable `name`. */
export function containerImage(name: string): string {
  const prefix = `${name}=`;
  const line = readFileSync(repositoryPath(VERSIONS_FILE), 'utf8')
    .split(/\r?\n/)
    .find((candidate) => candidate.startsWith(prefix));
  if (line === undefined) throw new Error(`${VERSIONS_FILE} has no variable ${name}`);
  return line.slice(prefix.length);
}
