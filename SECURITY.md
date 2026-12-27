# Security Policy

## Reporting a Vulnerability
If you discover a security or privacy issue in **VoidUI**, please open a private security advisory in the repository's **Security** tab rather than posting exploit details in a public issue.

Please include:
- A concise description of the issue and affected component.
- Steps to reproduce.
- Android version and device model (if relevant).

## Security Practices
- API keys and signing credentials are never committed to source control; configure secrets via environment variables or local CI secrets.
- Accessibility and Notification Listener services are strictly opt-in and user-enabled.
- Backups are exported locally only when triggered by the user.
