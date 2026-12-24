# Security Policy

## Supported Versions

Security fixes are applied to the latest release on the `main` branch.

| Version | Supported |
| --- | --- |
| Latest (`1.x`) | :white_check_mark: |
| Older releases | :x: |

## Reporting a Vulnerability

Because Mediarr handles user credentials, API keys, and access to self-hosted media servers over Tailscale or reverse proxies, please **do not report security vulnerabilities through public GitHub issues**.

Instead, please report vulnerabilities privately using **GitHub Private Vulnerability Reporting**:

👉 **[Report a vulnerability privately](https://github.com/estevanbs/mediarr/security/advisories/new)**

Please include:
- A clear description of the vulnerability and its potential impact
- Steps to reproduce (or a minimal proof-of-concept)
- Affected Mediarr version and Android version (and service version if relevant)

You can expect an acknowledgment within a few days, and we will coordinate a fix and disclosure timeline with you once confirmed.

## Security Notes for Users & Contributors

- **Credentials & Config**: All server URLs, API keys, and tokens are stored locally on-device via Android DataStore and are only sent to the server endpoints you configure.
- **Tailscale & HTTP**: Cleartext HTTP is permitted so Mediarr can reach services on Tailscale `100.x.y.z` / MagicDNS hosts (where traffic is encrypted by Tailscale's WireGuard tunnel). Never expose unencrypted HTTP services directly to the public internet.
- **Self-Signed TLS**: Keep **Trust self-signed certificates** disabled unless you specifically connect over HTTPS with a self-signed certificate inside your private network.
- **Config Export**: Exported JSON backups contain your API keys and credentials in plain text—store or delete them carefully after transferring devices.
