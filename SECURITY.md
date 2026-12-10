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
  - Strict owner isolation (`request.auth != null && request.auth.uid == userId`).
  - Server-timestamp enforcement (`request.time`), immutable `userId`/`createdAt`, strict field allowlists (`hasAll`/`hasOnly`/`affectedKeys`), and numeric bounds checks.
- **Google Sign-In via Credential Manager**:
  - No anonymous sign-in fallback (`signInAnonymously()` is prohibited).
- **CSV Formula Injection Protection (`TaxCsvExporter`)**:
  - Cell values beginning with `=`, `+`, `-`, `@`, `\t`, or `\r` are prefixed with `'` and RFC 4180 escaped.
- **Path Traversal Guard (`ReceiptStorage`)**:
  - Receipt image paths are validated with `canonicalFile` checks to stay strictly within `filesDir/receipts/`.
- **Minimal Permissions**:
  - Only `INTERNET` and `ACCESS_NETWORK_STATE` are requested; receipts use the zero-permission Android Photo Picker (`PickVisualMedia`).

---

## Maintainer Checklist Before Pushing

Never commit any of the following to git:
- Upload or release signing keystores (`*.jks`, `*.keystore`)
- `.env` or `local.properties` files containing secrets or API keys
- Real user financial exports (`.pdf`, `.csv`) or receipt photos
