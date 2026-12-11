import { describe, expect, it } from 'vitest';
import { FrontMatterError, readFrontMatter } from './frontmatter';

describe('readFrontMatter', () => {
  it('splits YAML front matter from the body', () => {
    const r = readFrontMatter('---\ntitle: Kafka\n---\n# Body\n', 'a.md');
    expect(r.data).toEqual({ title: 'Kafka' });
    expect(r.body).toBe('# Body\n');
  });
  it('accepts CRLF line endings', () => {
    expect(readFrontMatter('---\r\ntitle: Kafka\r\n---\r\nBody\r\n', 'a.md').data).toEqual({ title: 'Kafka' });
  });
  it('strips a UTF-8 BOM', () => {
    expect(readFrontMatter('\uFEFF---\ntitle: Kafka\n---\n', 'a.md').data).toEqual({ title: 'Kafka' });
  });
  it('reports the file when front matter is missing', () => {
    expect(() => readFrontMatter('# No front matter\n', 'docs/x.md')).toThrowError(
      expect.objectContaining({ file: 'docs/x.md', reason: 'missing-front-matter' }),
    );
  });
  it('reports the file when YAML is invalid', () => {
    expect(() => readFrontMatter('---\ntitle: [unclosed\n---\n', 'docs/y.md')).toThrowError(
      expect.objectContaining({ file: 'docs/y.md', reason: 'invalid-yaml' }),
    );
    expect(new FrontMatterError('f', 'invalid-yaml')).toBeInstanceOf(Error);
  });
});

describe('readFrontMatter edge cases', () => {
  it('reports the file when the closing delimiter is missing', () => {
    expect(() => readFrontMatter('---\ntitle: Kafka\n# Body\n', 'docs/z.md')).toThrowError(
      expect.objectContaining({ file: 'docs/z.md', reason: 'missing-front-matter' }),
    );
  });
  it('treats empty front matter as an empty mapping', () => {
    const r = readFrontMatter('---\n---\nBody\n', 'a.md');
    expect(r.data).toEqual({});
    expect(r.body).toBe('Body\n');
  });
  it('reports the file when the front matter is not a mapping', () => {
    expect(() => readFrontMatter('---\n- a\n- b\n---\n', 'docs/list.md')).toThrowError(
      expect.objectContaining({ file: 'docs/list.md', reason: 'invalid-yaml' }),
    );
  });
  it('puts the file name and the line within the file in the YAML error message', () => {
    expect(() => readFrontMatter('---\ntitle: Kafka\ntier: [unclosed\n---\n', 'docs/y.md')).toThrowError(
      /^docs\/y\.md: invalid-yaml: .* at line 3, column/,
    );
  });
});
