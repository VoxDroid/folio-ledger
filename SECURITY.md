# Security Policy

## Reporting a Vulnerability

If you discover a security vulnerability in **Folio** (for example, an issue in `firestore.rules`, CSV sanitization, `FileProvider` path handling, or authentication state checks):

1. **Please do not open a public GitHub issue** for unpatched vulnerabilities.
2. Report it privately using **GitHub Security Advisories** ("Report a vulnerability" under the repository's **Security** tab) or contact the repository maintainer directly.
3. Include clear reproduction steps, affected files, and potential impact. We aim to acknowledge reports promptly and release fixes before public disclosure.

---

## Security Architecture Highlights

Folio enforces defense-in-depth across client and backend boundaries:

- **Zero-Trust Cloud Firestore Rules (`firestore.rules`)**:
  - Global default-deny fallback (`allow read, write: if false;`).
  - Strict owner isolation (`request.auth != null && request.auth.uid == userId`) across all 7 user subcollections (`profile`, `clients`, `invoices`, `recurringTemplates`, `timeEntries`, `expenses`, `taxPayments`).
  - Timestamp bounds (`<= request.time`), immutable `userId`/`createdAt`, strict field allowlists (`hasAll`/`hasOnly`/`affectedKeys`), and numeric bounds checks (monetary cap at `10_000_000_000` cents, line items `1..25`, duration `1..864_000` seconds).
- **Strict Google Sign-In via Credential Manager**:
  - All ledger access is gated behind verified Google Sign-In (`GetSignInWithGoogleOption`).
  - Anonymous authentication (`signInAnonymously()`) and unauthenticated preview bypasses are absent from production builds.
- **CSV Formula Injection Protection (`TaxCsvExporter`)**:
  - Raw line breaks and tabs are normalized, and any cell whose first character or first non-whitespace character is `=`, `+`, `-`, or `@` is prefixed with `'` and RFC 4180 escaped.
- **Path Traversal Guard (`ReceiptStorage`)**:
  - Receipt image paths are validated with `canonicalPath.startsWith(canonicalBase + File.separator) && candidate.isFile` so only regular files strictly inside `filesDir/receipts/` can be opened.
- **Minimal Permissions**:
  - Only `INTERNET` and `ACCESS_NETWORK_STATE` are requested; receipts use the zero-permission Android Photo Picker (`PickVisualMedia`).

---

## Maintainer Checklist Before Pushing

Never commit any of the following to git:
- Upload or release signing keystores (`*.jks`, `*.keystore`)
- `.env` or `local.properties` files containing secrets or API keys
- Real user financial exports (`.pdf`, `.csv`) or receipt photos
