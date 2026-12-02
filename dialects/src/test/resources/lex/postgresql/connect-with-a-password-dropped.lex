# CONNECT carries a password, which double quotes would otherwise keep as a name (OpenTelemetry's sanitiser missed this:
# CVE-2026-54704).
== sql
CONNECT scott/"tiger"@orders
== dropped
credentials
