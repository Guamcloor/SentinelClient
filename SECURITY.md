# Security Policy

## Supported versions

Sentinel is under active development. Only the latest source revision is
considered supported.

## Reporting a vulnerability

Do not publish authentication tokens, account data, or exploitable security
details in a public issue.

Report security concerns privately to the repository owner through GitHub.
Include:

- the affected component;
- steps to reproduce;
- expected and actual behaviour;
- potential impact;
- any suggested remediation.

## Authentication and data handling

Sentinel:

- authenticates through the user's system browser;
- never asks for a Microsoft account password;
- stores reusable Microsoft authentication data locally;
- does not intentionally transmit credentials to third parties;
- does not provide cracked or offline authentication.

The local file below is sensitive and must never be committed or shared:

```text
config/authentication.json
```

It is excluded by `.gitignore`.
