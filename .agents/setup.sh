#!/usr/bin/env bash
set -euo pipefail

# Idempotent cloud environment setup for Health-is-Wealth (Linux).
# Installs JDK 17, Android SDK 37.2 build tools, pinned CI linters, a Maven Central
# GCS mirror Gradle init script (to avoid shared-IP HTTP 429 limits), and warms
# the Gradle dependency cache.

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ARCH="$(dpkg --print-architecture)"
JDK17_HOME="/usr/lib/jvm/java-17-openjdk-${ARCH}"

KTLINT_VERSION="1.5.0"
KTLINT_SHA256="a16be01dcc480aab2f55f444b620142152f66e31564b3b9376506d624c28a2ad"
DETEKT_VERSION="2.0.0-alpha.8"
DETEKT_SHA256="4d8af2c82dfd6931df77a45e5156a07b7c875e7c7751046eaa79a349be21c6b6"
COMPOSE_RULES_VERSION="0.7.0"
COMPOSE_RULES_DETEKT_SHA256="b58937bdf1028f3e6969737499906bd5e6454fbfb58d7c02428eb158dca0f68d"
ACTIONLINT_VERSION="1.7.12"
ACTIONLINT_SHA256_AMD64="8aca8db96f1b94770f1b0d72b6dddcb1ebb8123cb3712530b08cc387b349a3d8"
ACTIONLINT_SHA256_ARM64="325e971b6ba9bfa504672e29be93c24981eeb1c07576d730e9f7c8805afff0c6"

run_root() {
  if [ "$(id -u)" -eq 0 ]; then
    "$@"
  else
    sudo "$@"
  fi
}

missing_apt_pkgs=()
if [ ! -d "$JDK17_HOME" ]; then
  missing_apt_pkgs+=("openjdk-17-jdk-headless")
fi
if ! command -v shellcheck >/dev/null 2>&1; then
  missing_apt_pkgs+=("shellcheck")
fi

if [ "${#missing_apt_pkgs[@]}" -gt 0 ]; then
  echo "Installing apt packages: ${missing_apt_pkgs[*]}"
  run_root env DEBIAN_FRONTEND=noninteractive apt-get update -qq
  run_root env DEBIAN_FRONTEND=noninteractive apt-get install -y -qq --no-install-recommends \
    "${missing_apt_pkgs[@]}"
fi

touch "$HOME/.bashrc"
sed -i '/case \$- in/,/esac/d' "$HOME/.bashrc"

add_bashrc_line() {
  local line="$1"
  grep -qxF "$line" "$HOME/.bashrc" 2>/dev/null || printf '%s\n' "$line" >> "$HOME/.bashrc"
}

add_bashrc_line "export JAVA_HOME=\"${JDK17_HOME}\""
# shellcheck disable=SC2016
add_bashrc_line 'export ANDROID_HOME="${ANDROID_HOME:-/opt/android-sdk}"'
# shellcheck disable=SC2016
add_bashrc_line 'case ":$PATH:" in *":$JAVA_HOME/bin:"*) ;; *) export PATH="$JAVA_HOME/bin:$PATH" ;; esac'
# shellcheck disable=SC2016
add_bashrc_line 'case ":$PATH:" in *":$HOME/.local/bin:"*) ;; *) export PATH="$HOME/.local/bin:$PATH" ;; esac'

export JAVA_HOME="$JDK17_HOME"
export ANDROID_HOME="${ANDROID_HOME:-/opt/android-sdk}"
case ":$PATH:" in *":$JAVA_HOME/bin:"*) ;; *) export PATH="$JAVA_HOME/bin:$PATH" ;; esac
case ":$PATH:" in *":$HOME/.local/bin:"*) ;; *) export PATH="$HOME/.local/bin:$PATH" ;; esac

mkdir -p "$HOME/.local/bin" "$HOME/.local/share/detekt-plugins" "$HOME/.gradle/init.d"

SDK_ROOT="$ANDROID_HOME"
SDKMANAGER="$SDK_ROOT/cmdline-tools/latest/bin/sdkmanager"
if [ ! -d "$SDK_ROOT/platforms/android-37.2" ] ||
   [ ! -d "$SDK_ROOT/build-tools/37.0.0" ] ||
   [ ! -d "$SDK_ROOT/platform-tools" ]; then
  if [ ! -x "$SDKMANAGER" ]; then
    echo "Error: Android sdkmanager not found at $SDKMANAGER" >&2
    exit 1
  fi
  echo "Installing Android SDK Platform 37.2, Build Tools 37.0.0, and Platform-Tools..."
  (
    set +o pipefail
    yes | "$SDKMANAGER" --licenses >/dev/null || true
  )
  "$SDKMANAGER" --install "platforms;android-37.2" "build-tools;37.0.0" "platform-tools"
fi

if [ ! -x "$HOME/.local/bin/ktlint" ] ||
   ! "$HOME/.local/bin/ktlint" --version 2>/dev/null | grep -Fq "$KTLINT_VERSION"; then
  echo "Installing ktlint ${KTLINT_VERSION}..."
  tmp_ktlint="$(mktemp)"
  curl -fsSL -o "$tmp_ktlint" \
    "https://github.com/pinterest/ktlint/releases/download/${KTLINT_VERSION}/ktlint"
  printf '%s  %s\n' "$KTLINT_SHA256" "$tmp_ktlint" | sha256sum --check -
  chmod +x "$tmp_ktlint"
  mv "$tmp_ktlint" "$HOME/.local/bin/ktlint"
fi

DETEKT_DIR="$HOME/.local/share/detekt-cli-${DETEKT_VERSION}"
if [ ! -x "$DETEKT_DIR/bin/detekt-cli" ] ||
   ! "$HOME/.local/bin/detekt-cli" --version 2>/dev/null | grep -Fq "$DETEKT_VERSION"; then
  echo "Installing detekt-cli ${DETEKT_VERSION}..."
  tmp_detekt="$(mktemp -d)"
  curl -fsSL -o "$tmp_detekt/detekt-cli.zip" \
    "https://github.com/detekt/detekt/releases/download/v${DETEKT_VERSION}/detekt-cli-${DETEKT_VERSION}.zip"
  printf '%s  %s\n' "$DETEKT_SHA256" "$tmp_detekt/detekt-cli.zip" | sha256sum --check -
  unzip -q "$tmp_detekt/detekt-cli.zip" -d "$tmp_detekt"
  rm -rf "$DETEKT_DIR"
  mv "$tmp_detekt/detekt-cli-${DETEKT_VERSION}" "$DETEKT_DIR"
  ln -sfn "$DETEKT_DIR/bin/detekt-cli" "$HOME/.local/bin/detekt-cli"
  rm -rf "$tmp_detekt"
fi

COMPOSE_PLUGIN_JAR="$HOME/.local/share/detekt-plugins/detekt-compose-${COMPOSE_RULES_VERSION}-slim.jar"
if [ ! -f "$COMPOSE_PLUGIN_JAR" ] ||
   ! printf '%s  %s\n' "$COMPOSE_RULES_DETEKT_SHA256" "$COMPOSE_PLUGIN_JAR" | sha256sum --check - >/dev/null 2>&1; then
  echo "Installing detekt-compose ${COMPOSE_RULES_VERSION} plugin JAR..."
  tmp_compose_jar="$(mktemp)"
  curl -fsSL -o "$tmp_compose_jar" \
    "https://github.com/mrmans0n/compose-rules/releases/download/v${COMPOSE_RULES_VERSION}/detekt-compose-${COMPOSE_RULES_VERSION}-slim.jar"
  printf '%s  %s\n' "$COMPOSE_RULES_DETEKT_SHA256" "$tmp_compose_jar" | sha256sum --check -
  mv "$tmp_compose_jar" "$COMPOSE_PLUGIN_JAR"
fi

if [ ! -x "$HOME/.local/bin/actionlint" ] ||
   ! "$HOME/.local/bin/actionlint" -version 2>/dev/null | head -n 1 | grep -Fq "$ACTIONLINT_VERSION"; then
  echo "Installing actionlint ${ACTIONLINT_VERSION}..."
  case "$ARCH" in
    amd64) actionlint_sha256="$ACTIONLINT_SHA256_AMD64" ;;
    arm64) actionlint_sha256="$ACTIONLINT_SHA256_ARM64" ;;
    *)
      echo "Error: Unsupported architecture '$ARCH' for pinned actionlint checksum." >&2
      exit 1
      ;;
  esac
  tmp_actionlint="$(mktemp -d)"
  curl -fsSL -o "$tmp_actionlint/actionlint.tar.gz" \
    "https://github.com/rhysd/actionlint/releases/download/v${ACTIONLINT_VERSION}/actionlint_${ACTIONLINT_VERSION}_linux_${ARCH}.tar.gz"
  printf '%s  %s\n' "$actionlint_sha256" "$tmp_actionlint/actionlint.tar.gz" | sha256sum --check -
  tar -xzf "$tmp_actionlint/actionlint.tar.gz" -C "$tmp_actionlint" actionlint
  chmod +x "$tmp_actionlint/actionlint"
  mv "$tmp_actionlint/actionlint" "$HOME/.local/bin/actionlint"
  rm -rf "$tmp_actionlint"
fi

cat <<'EOF' > "$HOME/.gradle/init.d/maven-central-mirror.gradle"
// Redirect Maven Central to Google's official GCS Maven Central mirror to avoid
// HTTP 429 rate limits on shared cloud VM NAT egress IPs.
// Set DISABLE_MAVEN_CENTRAL_MIRROR=1 to bypass.
if (System.getenv("DISABLE_MAVEN_CENTRAL_MIRROR") == "1") {
    return
}

def mirrorUrl = "https://maven-central.storage-download.googleapis.com/maven2/"
def rewriteMavenCentral = { repo ->
    if (repo instanceof org.gradle.api.artifacts.repositories.MavenArtifactRepository) {
        def urlStr = repo.url?.toString()
        if (urlStr != null && (
            urlStr.startsWith("https://repo.maven.apache.org/maven2") ||
            urlStr.startsWith("https://repo1.maven.org/maven2")
        )) {
            repo.setUrl(mirrorUrl)
        }
    }
}

gradle.beforeSettings { settings ->
    settings.pluginManagement.repositories.all(rewriteMavenCentral)
    settings.dependencyResolutionManagement.repositories.all(rewriteMavenCentral)
}

gradle.allprojects { proj ->
    proj.buildscript.repositories.all(rewriteMavenCentral)
}
EOF

echo "Warming Gradle wrapper & unit test caches..."
(cd "$REPO_ROOT" && ./gradlew :core:domain:jvmTest :core:designsystem:testAndroidHostTest :feature:dashboard:testAndroidHostTest :composeApp:testAndroidHostTest :androidApp:testDebugUnitTest --no-daemon)
echo "Environment setup complete."
