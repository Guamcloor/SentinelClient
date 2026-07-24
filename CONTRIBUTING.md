# Contributing

Sentinel is currently an early-stage project. Small, focused pull requests
are preferred.

## Development requirements

- Java 21 or newer
- Maven 3.9 or newer
- Git

## Workflow

1. Fork the repository.
2. Create a descriptive branch.
3. Make one focused change.
4. Run `mvn clean verify`.
5. Open a pull request describing the change and how it was tested.

## Expectations

- Do not commit tokens, logs, compiled files, or account data.
- Keep authentication, networking, and launcher concerns separated.
- Add validation and useful error messages for network-facing code.
- Avoid changes intended to bypass Microsoft, Xbox, Mojang, or server rules.
