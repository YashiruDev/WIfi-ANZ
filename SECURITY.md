# Security Policy

## Reporting a vulnerability

Please report security issues privately through GitHub's
**Security -> Report a vulnerability** form on this repository rather than opening a public issue.

## Handling of secrets

- No credentials are committed. Configuration is read from environment variables; see `.env.example`.
- Never commit a real `.env` file. If a key is exposed, revoke and rotate it immediately.
