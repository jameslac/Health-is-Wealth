#!/usr/bin/env bash
set -euo pipefail

# Builds and wirelessly deploys Health is Wealth to a paired iPhone via Xcode + devicectl.
# Also refreshes Apple's free Personal Team 7-day signing profile in place without wiping data.

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/../.." && pwd)"

DEVICE_ID="${IOS_DEVICE_ID:-}"
CONFIGURATION="Debug"
DO_PULL=0
SKIP_IF_OFFLINE=0
LIST_DEVICES=0

usage() {
  cat <<'EOF'
Usage: deploy-ios.sh [options]

Options:
  --list                      List paired iOS devices (for finding your device name or ID)
  --device <name-or-id>       Target iPhone name or CoreDevice ID (or set IOS_DEVICE_ID)
  --pull                      Run 'git pull --ff-only' before building
  --skip-if-offline           Exit 0 silently if the iPhone is not reachable on Wi-Fi/USB
  --configuration <Debug|Release>
                              Xcode build configuration (default: Debug)
  -h, --help                  Show this help message
EOF
}

while [ "$#" -gt 0 ]; do
  case "$1" in
    --list)
      LIST_DEVICES=1
      shift
      ;;
    --device)
      if [ "$#" -lt 2 ]; then
        echo "Error: --device requires a value." >&2
        exit 1
      fi
      DEVICE_ID="$2"
      shift 2
      ;;
    --pull)
      DO_PULL=1
      shift
      ;;
    --skip-if-offline)
      SKIP_IF_OFFLINE=1
      shift
      ;;
    --configuration)
      if [ "$#" -lt 2 ]; then
        echo "Error: --configuration requires Debug or Release." >&2
        exit 1
      fi
      CONFIGURATION="$2"
      shift 2
      ;;
    -h|--help)
      usage
      exit 0
      ;;
    *)
      echo "Error: Unknown option '$1'." >&2
      usage >&2
      exit 1
      ;;
  esac
done

export PATH="/opt/homebrew/opt/openjdk@17/bin:/opt/homebrew/bin:/usr/local/bin:$PATH"
if [ -z "${JAVA_HOME:-}" ]; then
  if [ -d "/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home" ]; then
    export JAVA_HOME="/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home"
  elif [ -x "/usr/libexec/java_home" ]; then
    resolved_java_home="$(/usr/libexec/java_home -v 17 2>/dev/null || true)"
    if [ -n "$resolved_java_home" ]; then
      export JAVA_HOME="$resolved_java_home"
    fi
  fi
fi

if [ "$LIST_DEVICES" -eq 1 ]; then
  xcrun devicectl list devices
  exit 0
fi

if [ -z "$DEVICE_ID" ]; then
  echo "Error: Missing --device <name-or-id> (or IOS_DEVICE_ID)." >&2
  echo "Run '$0 --list' to see paired iPhones." >&2
  exit 1
fi

LOCAL_XCCONFIG="$REPO_ROOT/iosApp/Configuration/Local.xcconfig"
if [ ! -f "$LOCAL_XCCONFIG" ]; then
  echo "Error: Missing $LOCAL_XCCONFIG." >&2
  echo "Copy iosApp/Configuration/Local.xcconfig.example to Local.xcconfig first." >&2
  exit 1
fi

if [ "$SKIP_IF_OFFLINE" -eq 1 ]; then
  if ! xcrun devicectl device info details --device "$DEVICE_ID" >/dev/null 2>&1; then
    echo "iPhone '$DEVICE_ID' is currently unreachable; skipping refresh."
    exit 0
  fi
fi

if [ "$DO_PULL" -eq 1 ]; then
  git -C "$REPO_ROOT" pull --ff-only
fi

DERIVED_DATA_PATH="$REPO_ROOT/iosApp/build/derived-data"

xcodebuild \
  -project "$REPO_ROOT/iosApp/iosApp.xcodeproj" \
  -scheme iosApp \
  -configuration "$CONFIGURATION" \
  -destination 'generic/platform=iOS' \
  -derivedDataPath "$DERIVED_DATA_PATH" \
  -allowProvisioningUpdates \
  build

APP_BUNDLE="$DERIVED_DATA_PATH/Build/Products/${CONFIGURATION}-iphoneos/iosApp.app"
if [ ! -d "$APP_BUNDLE" ]; then
  echo "Error: Expected built app bundle at $APP_BUNDLE." >&2
  exit 1
fi

xcrun devicectl device install app --device "$DEVICE_ID" "$APP_BUNDLE"
echo "Successfully installed $APP_BUNDLE onto '$DEVICE_ID'."
