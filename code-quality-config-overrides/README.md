# Code Quality Config Overrides

What this project adds to the shared gate and updater of [code-quality-config](../code-quality-config/scripts/README.md), whose guide explains
all of it:

- `checkstyle-suppression.xml`: Checkstyle violations that this project accepts, on top of the shared ones.
- `gate.conf`: settings of the gate.
- `gate.d/java.sh`: replaces the shared step, as the integration and UI tests need the development containers to be running.
- `gate.d/grype.sh`: scans the production images for known vulnerabilities.
- `grype.yaml`: settings of that scan, on top of the shared ones.
- `update.conf`: settings of the updater.
