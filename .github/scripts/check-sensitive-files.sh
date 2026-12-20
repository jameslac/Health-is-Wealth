#!/usr/bin/env bash
set -euo pipefail

# Enforces AGENTS.md Public Repository Hygiene rules by blocking tracked files
# that commonly contain secrets, signing keys, local configs, or personal health exports.

found=0

is_allowed_env_template() {
  local base_lower="$1"
  case "$base_lower" in
    .env.example|.env.sample|.env.template)
      return 0
      ;;
    *)
      return 1
      ;;
  esac
}

is_synthetic_fixture_path() {
  local path_lower="$1"
  case "$path_lower" in
    */src/test/*|src/test/*|*/src/commontest/*|src/commontest/*|*/src/androidtest/*|src/androidtest/*|*/src/androidunittest/*|src/androidunittest/*|*/src/iostest/*|src/iostest/*|*/src/jvmtest/*|src/jvmtest/*|*/fixtures/*|fixtures/*)
      return 0
      ;;
    *)
      return 1
      ;;
  esac
}

report_violation() {
  local file="$1"
  local reason="$2"
  if [ "$found" -eq 0 ]; then
    echo "::error::Public repository hygiene check failed. Sensitive or restricted files are tracked in git:"
  fi
  echo "  - ${file} (${reason})"
  found=1
}

while IFS= read -r -d '' file; do
  file_lower=$(printf '%s' "$file" | tr '[:upper:]' '[:lower:]')
  base_lower=$(basename "$file_lower")

  case "$base_lower" in
    *.keystore|*.jks|*.p12|*.pfx|*.pem|*.key|*.p8|*.mobileprovision|keystore.properties|*.secrets.properties)
      report_violation "$file" "signing key, provisioning profile, or private key material"
      ;;
    local.properties|local.xcconfig|google-services.json|googleservice-info.plist|*service-account*.json)
      report_violation "$file" "local or credential configuration file"
      ;;
    .env|.env.*)
      if ! is_allowed_env_template "$base_lower"; then
        report_violation "$file" "environment secrets file; use .env.example for templates"
      fi
      ;;
    *.fit|*.gpx|*.tcx|*.csv|*.db|*.sqlite|*.sqlite3)
      if ! is_synthetic_fixture_path "$file_lower"; then
        report_violation "$file" "possible personal health/activity export or local SQLite database outside synthetic test/fixtures path"
      fi
      ;;
  esac
done < <(git ls-files -z)

if [ "$found" -ne 0 ]; then
  echo ""
  echo "See AGENTS.md (Public Repository Hygiene). Remove sensitive files from git and add them to .gitignore."
  exit 1
fi

echo "Sensitive file check passed (no restricted files tracked)."
