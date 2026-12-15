# Security policy

## Supported versions

Security fixes target the latest release and the `main` branch. Older 0.x versions get no separate fixes. Update to the latest release before you check whether a problem still occurs.

## Report a vulnerability

1. Use GitHub's [private vulnerability report form](https://github.com/kacigaya/cirvue/security/advisories/new).
2. Include the app version or commit, the Android version, the phone model, the affected feature, and the expected impact.
3. Give the smallest steps that reproduce the problem.
4. Remove personal data, screenshots of private content, credentials, and signing keys.

If private reporting is unavailable, open an issue that asks for a private channel. Do not put the vulnerability details or an exploit in that public issue.

There is no fixed response or fix deadline. Keep the details private while the maintainer reviews the report and prepares a fix.

## Scope

Report any path that lets an image leave the phone other than the user's own share-sheet choice, unintended disclosure of screen content, unsafe handling of downloaded models, and defects that cross an app security boundary. Include dependency vulnerabilities (ONNX Runtime, llama.cpp) when you can show how they affect the app.

[PRIVACY.md](PRIVACY.md) describes the intended network requests and local storage. For ordinary bugs and feature requests, use the [issue tracker](https://github.com/kacigaya/cirvue/issues).
