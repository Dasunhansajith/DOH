import { describe, expect, it } from 'vitest';
import { parseQrTicketInput } from './qrTokenParser';

const SAMPLE_TOKEN = 'AbCdEfGhIjKlMnOpQrStUvWxYz0123456789_-abcdefG';

describe('parseQrTicketInput', () => {
  it('extracts and validates a token from a full verification URL', () => {
    const result = parseQrTicketInput(
      `  https://dropofhope.vercel.app/ticket/verify?token=${SAMPLE_TOKEN}  `,
    );

    expect(result).toEqual({
      valid: true,
      kind: 'url_token',
      submitValue: SAMPLE_TOKEN,
      rawValue: `https://dropofhope.vercel.app/ticket/verify?token=${SAMPLE_TOKEN}`,
    });
  });

  it('extracts a token from a relative verification path', () => {
    const result = parseQrTicketInput(`/ticket/verify?token=${SAMPLE_TOKEN}`);

    expect(result.valid).toBe(true);
    if (result.valid) {
      expect(result.kind).toBe('url_token');
      expect(result.submitValue).toBe(SAMPLE_TOKEN);
    }
  });

  it('accepts raw well-formed ticket tokens', () => {
    const result = parseQrTicketInput(SAMPLE_TOKEN);

    expect(result).toEqual({
      valid: true,
      kind: 'raw_token',
      submitValue: SAMPLE_TOKEN,
      rawValue: SAMPLE_TOKEN,
    });
  });

  it('normalizes DOH- and REG- manual ticket references to uppercase', () => {
    const ticketRes = parseQrTicketInput('doh-a1b2c3d4');
    expect(ticketRes).toEqual({
      valid: true,
      kind: 'ticket_ref',
      submitValue: 'DOH-A1B2C3D4',
      rawValue: 'doh-a1b2c3d4',
    });

    const regRes = parseQrTicketInput('reg-9f8e7d6c');
    expect(regRes).toEqual({
      valid: true,
      kind: 'reg_ref',
      submitValue: 'REG-9F8E7D6C',
      rawValue: 'reg-9f8e7d6c',
    });
  });

  it('rejects empty input, unrelated URLs, and short or malformed codes', () => {
    const empty = parseQrTicketInput('   ');
    expect(empty.valid).toBe(false);
    if (!empty.valid) expect(empty.reason).toBe('empty');

    const unrelatedUrl = parseQrTicketInput('https://example.com/menu');
    expect(unrelatedUrl.valid).toBe(false);
    if (!unrelatedUrl.valid) expect(unrelatedUrl.reason).toBe('unrecognized');

    const shortTokenUrl = parseQrTicketInput('https://dropofhope.vercel.app/ticket/verify?token=short');
    expect(shortTokenUrl.valid).toBe(false);

    const randomCode = parseQrTicketInput('HELLO-12345');
    expect(randomCode.valid).toBe(false);
  });
});

