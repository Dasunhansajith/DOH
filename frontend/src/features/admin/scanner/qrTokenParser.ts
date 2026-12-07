const VALID_TOKEN_PATTERN = /^[A-Za-z0-9_-]{43,128}$/;
const TICKET_REF_PATTERN = /^DOH-([A-Fa-f0-9]{6,12})$/i;
const REG_REF_PATTERN = /^REG-([A-Fa-f0-9]{6,12})$/i;

export type QrInputKind = 'url_token' | 'raw_token' | 'ticket_ref' | 'reg_ref';

export type ParsedQrTicketResult =
  | {
      valid: true;
      kind: QrInputKind;
      submitValue: string;
      rawValue: string;
    }
  | {
      valid: false;
      reason: 'empty' | 'unrecognized';
      message: string;
    };

function extractTokenFromUrlLikeInput(input: string): string | null {
  try {
    const parsedUrl = new URL(input, 'https://dropsofhope.local');
    const token = parsedUrl.searchParams.get('token')?.trim();
    if (token && VALID_TOKEN_PATTERN.test(token)) {
      return token;
    }
  } catch {
    // Fall back to direct query extraction for malformed URL strings.
  }

  const queryMatch = input.match(/(?:^|[?&])token=([^&#\s]+)/i);
  if (queryMatch?.[1]) {
    try {
      const decoded = decodeURIComponent(queryMatch[1]).trim();
      if (VALID_TOKEN_PATTERN.test(decoded)) {
        return decoded;
      }
    } catch {
      const rawCandidate = queryMatch[1].trim();
      if (VALID_TOKEN_PATTERN.test(rawCandidate)) {
        return rawCandidate;
      }
    }
  }

  return null;
}

/**
 * Validates and normalizes scanned QR payloads and manual ticket/registration codes
 * against the exact formats accepted by POST /api/admin/check-ins/verify.
 */
export function parseQrTicketInput(rawValue: string): ParsedQrTicketResult {
  const trimmed = rawValue.trim();
  if (!trimmed) {
    return {
      valid: false,
      reason: 'empty',
      message: 'Enter a ticket reference (DOH-...), registration reference (REG-...), or QR token.',
    };
  }

  if (trimmed.includes('://') || trimmed.startsWith('/') || /(?:^|[?&])token=/i.test(trimmed)) {
    const token = extractTokenFromUrlLikeInput(trimmed);
    if (token) {
      return {
        valid: true,
        kind: 'url_token',
        submitValue: token,
        rawValue: trimmed,
      };
    }

    return {
      valid: false,
      reason: 'unrecognized',
      message:
        'This QR code is not a valid Drops of Hope donor ticket. Scan the donor pass QR code or enter DOH-/REG- manually.',
    };
  }

  if (VALID_TOKEN_PATTERN.test(trimmed)) {
    return {
      valid: true,
      kind: 'raw_token',
      submitValue: trimmed,
      rawValue: trimmed,
    };
  }

  if (TICKET_REF_PATTERN.test(trimmed)) {
    return {
      valid: true,
      kind: 'ticket_ref',
      submitValue: trimmed.toUpperCase(),
      rawValue: trimmed,
    };
  }

  if (REG_REF_PATTERN.test(trimmed)) {
    return {
      valid: true,
      kind: 'reg_ref',
      submitValue: trimmed.toUpperCase(),
      rawValue: trimmed,
    };
  }

  return {
    valid: false,
    reason: 'unrecognized',
    message:
      'Unrecognized ticket code or QR payload. Scan a valid Drops of Hope pass or enter DOH-XXXXXXXX / REG-XXXXXXXX.',
  };
}

