import { parse } from 'yaml';

export type FrontMatterFailure = 'missing-front-matter' | 'invalid-yaml';

/** A markdown file whose front matter cannot be read. The message always starts with the file path. */
export class FrontMatterError extends Error {
  readonly file: string;
  readonly reason: FrontMatterFailure;

  constructor(file: string, reason: FrontMatterFailure, detail?: string) {
    super(detail === undefined ? `${file}: ${reason}` : `${file}: ${reason}: ${detail}`);
    this.name = 'FrontMatterError';
    this.file = file;
    this.reason = reason;
  }
}

// Opening "---" on the first line, closing "---" on a line of its own; the block between them may be empty.
const FRONT_MATTER = /^---[ \t]*\n(?:([\s\S]*?)\n)?---[ \t]*(?:\n|$)/;

/**
 * Splits a markdown file into its YAML front matter and the body after it.
 * A UTF-8 BOM is dropped and CRLF line endings are turned into LF, so the body always uses LF.
 */
export function readFrontMatter(text: string, file: string): { data: Record<string, unknown>; body: string } {
  const normalized = text.replace(/^\uFEFF/, '').replace(/\r\n/g, '\n');
  const match = FRONT_MATTER.exec(normalized);
  if (match === null) {
    throw new FrontMatterError(file, 'missing-front-matter');
  }
  return { data: parseMapping(match[1] ?? '', file), body: normalized.slice(match[0].length) };
}

function parseMapping(yamlText: string, file: string): Record<string, unknown> {
  let value: unknown;
  try {
    // The leading newline stands in for the opening "---" line, so the parser reports line numbers of the file.
    value = parse(`\n${yamlText}`, { logLevel: 'error' });
  } catch (error) {
    throw new FrontMatterError(file, 'invalid-yaml', firstLine(error));
  }
  if (value === null || value === undefined) {
    return {};
  }
  if (typeof value !== 'object' || Array.isArray(value)) {
    throw new FrontMatterError(file, 'invalid-yaml', 'front matter must be a mapping of keys to values');
  }
  return value as Record<string, unknown>;
}

// A YAML parse error message carries a code frame after its first line; the first line has the position.
function firstLine(error: unknown): string {
  const message = error instanceof Error ? error.message : String(error);
  return (message.split('\n', 1)[0] ?? message).replace(/:$/, '');
}
