#!/bin/bash

set -e

echo ""
echo "============================================"
echo " DevTools - Production Builder"
echo "============================================"
echo ""

# ===========================================
# Configuration
# ===========================================
APP_NAME="DevTools"
APP_VERSION="1.0.0"
MAIN_CLASS="uz.khoshimjonov.devtools.DevToolsApp"
VENDOR="Khoshimjonov"
DESCRIPTION="Developer Tools - Format, Port Manager"
LOCALES="en,ru,uz"

BUILD_DIR="build"
TEMP_DIR="$BUILD_DIR/temp"
RELEASE_DIR="$BUILD_DIR/release"

# ===========================================
# Pre-flight checks
# ===========================================
echo "[Prerequisites]"
echo ""

# Check JAVA_HOME
if [ -z "$JAVA_HOME" ]; then
    echo "[ERROR] JAVA_HOME is not set."
    echo "        Please set JAVA_HOME to your JDK 17+ installation."
    exit 1
fi

if [ ! -f "$JAVA_HOME/bin/java" ]; then
    echo "[ERROR] Java not found at JAVA_HOME: $JAVA_HOME"
    exit 1
fi

echo "  JAVA_HOME: $JAVA_HOME"
echo "  Java Version:"
"$JAVA_HOME/bin/java" -version 2>&1 | grep -i "version"
echo ""

# Check Maven
if ! command -v mvn &> /dev/null; then
    echo "[ERROR] Maven not found in PATH."
    echo "        Please install Maven and add it to PATH."
    exit 1
fi
echo "  Maven: Found"
echo ""

# Check icon file
ICON_PATH="src/main/resources/icon.png"
ICON_OPTION=""
if [ -f "$ICON_PATH" ]; then
    echo "  Icon: Found [$ICON_PATH]"
    ICON_OPTION="--icon $ICON_PATH"
else
    echo "  Icon: Not found [using default]"
fi
echo ""

# ===========================================
# Step 1: Clean previous builds
# ===========================================
echo "[1/7] Cleaning previous builds..."

rm -rf "$BUILD_DIR"
mkdir -p "$TEMP_DIR/input"
mkdir -p "$RELEASE_DIR/linux"
mkdir -p "$RELEASE_DIR/linux-debug"
mkdir -p "$RELEASE_DIR/cross-platform"

echo "  Done."
echo ""

# ===========================================
# Step 2: Build with Maven
# ===========================================
echo "[2/7] Building with Maven..."

mvn clean package -DskipTests -q

if [ ! -f "target/$APP_NAME.jar" ]; then
    echo "[ERROR] JAR file not found: target/$APP_NAME.jar"
    echo "        Check maven-shade-plugin configuration in pom.xml"
    echo ""
    echo "        Available JARs in target:"
    ls -la target/*.jar 2>/dev/null || echo "        (none)"
    exit 1
fi

cp "target/$APP_NAME.jar" "$TEMP_DIR/input/"

echo "  Done."
echo ""

# ===========================================
# Step 3: Create cross-platform package
# ===========================================
echo "[3/7] Creating cross-platform package..."

cp "target/$APP_NAME.jar" "$RELEASE_DIR/cross-platform/"

cat > "$RELEASE_DIR/cross-platform/run-windows.bat" << 'EOF'
@echo off
title DevTools
java -jar "DevTools.jar" %*
if errorlevel 1 pause
EOF

cat > "$RELEASE_DIR/cross-platform/run-linux-mac.sh" << 'EOF'
#!/bin/bash
cd "$(dirname "$0")"
java -jar DevTools.jar "$@"
EOF
chmod +x "$RELEASE_DIR/cross-platform/run-linux-mac.sh"

cat > "$RELEASE_DIR/cross-platform/README.txt" << EOF
================================================================
 $APP_NAME v$APP_VERSION
 $DESCRIPTION
================================================================

REQUIREMENTS: Java 17 or later

WINDOWS: Double-click run-windows.bat
LINUX/MAC: chmod +x run-linux-mac.sh && ./run-linux-mac.sh

USAGE:
  - Click tray icon to see active developer ports
  - Right-click tray icon for settings
  - Use Alt+Shift+F to format selected text or clipboard
================================================================
EOF

echo "  Done."
echo ""

# ===========================================
# Step 4: Create custom JRE with jlink
# ===========================================
echo "[4/7] Creating custom JRE with jlink..."

"$JAVA_HOME/bin/jlink" \
    --add-modules java.base,java.desktop,java.logging,java.prefs,java.management,java.naming,jdk.unsupported,jdk.localedata \
    --include-locales=$LOCALES \
    --strip-debug \
    --no-man-pages \
    --no-header-files \
    --compress=zip-6 \
    --output "$TEMP_DIR/runtime"

echo "  Done."
echo ""

# ===========================================
# Step 5: Create Linux production build
# ===========================================
echo "[5/7] Creating Linux production build..."

JPACKAGE_OPTS="--type app-image"
JPACKAGE_OPTS="$JPACKAGE_OPTS --name $APP_NAME"
JPACKAGE_OPTS="$JPACKAGE_OPTS --input $TEMP_DIR/input"
JPACKAGE_OPTS="$JPACKAGE_OPTS --main-jar $APP_NAME.jar"
JPACKAGE_OPTS="$JPACKAGE_OPTS --main-class $MAIN_CLASS"
JPACKAGE_OPTS="$JPACKAGE_OPTS --runtime-image $TEMP_DIR/runtime"
JPACKAGE_OPTS="$JPACKAGE_OPTS --dest $RELEASE_DIR/linux"
JPACKAGE_OPTS="$JPACKAGE_OPTS --app-version $APP_VERSION"
JPACKAGE_OPTS="$JPACKAGE_OPTS --vendor $VENDOR"
JPACKAGE_OPTS="$JPACKAGE_OPTS --description \"$DESCRIPTION\""
JPACKAGE_OPTS="$JPACKAGE_OPTS --java-options -Xmx128m"
JPACKAGE_OPTS="$JPACKAGE_OPTS --java-options -Dfile.encoding=UTF-8"
JPACKAGE_OPTS="$JPACKAGE_OPTS --java-options -Dapp.version=$APP_VERSION"
JPACKAGE_OPTS="$JPACKAGE_OPTS --java-options -Djava.awt.headless=false"

if [ -n "$ICON_OPTION" ]; then
    JPACKAGE_OPTS="$JPACKAGE_OPTS $ICON_OPTION"
fi

eval "$JAVA_HOME/bin/jpackage $JPACKAGE_OPTS"

echo "  Done."
echo ""

# ===========================================
# Step 6: Create Linux debug build
# ===========================================
echo "[6/7] Creating Linux debug build..."

JPACKAGE_DEBUG_OPTS="--type app-image"
JPACKAGE_DEBUG_OPTS="$JPACKAGE_DEBUG_OPTS --name ${APP_NAME}-Debug"
JPACKAGE_DEBUG_OPTS="$JPACKAGE_DEBUG_OPTS --input $TEMP_DIR/input"
JPACKAGE_DEBUG_OPTS="$JPACKAGE_DEBUG_OPTS --main-jar $APP_NAME.jar"
JPACKAGE_DEBUG_OPTS="$JPACKAGE_DEBUG_OPTS --main-class $MAIN_CLASS"
JPACKAGE_DEBUG_OPTS="$JPACKAGE_DEBUG_OPTS --runtime-image $TEMP_DIR/runtime"
JPACKAGE_DEBUG_OPTS="$JPACKAGE_DEBUG_OPTS --dest $RELEASE_DIR/linux-debug"
JPACKAGE_DEBUG_OPTS="$JPACKAGE_DEBUG_OPTS --app-version $APP_VERSION"
JPACKAGE_DEBUG_OPTS="$JPACKAGE_DEBUG_OPTS --vendor $VENDOR"
JPACKAGE_DEBUG_OPTS="$JPACKAGE_DEBUG_OPTS --description \"$DESCRIPTION (Debug)\""
JPACKAGE_DEBUG_OPTS="$JPACKAGE_DEBUG_OPTS --java-options -Xmx128m"
JPACKAGE_DEBUG_OPTS="$JPACKAGE_DEBUG_OPTS --java-options -Dfile.encoding=UTF-8"
JPACKAGE_DEBUG_OPTS="$JPACKAGE_DEBUG_OPTS --java-options -Dapp.version=$APP_VERSION"
JPACKAGE_DEBUG_OPTS="$JPACKAGE_DEBUG_OPTS --java-options -Dapp.debug=true"
JPACKAGE_DEBUG_OPTS="$JPACKAGE_DEBUG_OPTS --java-options -Djava.awt.headless=false"

if [ -n "$ICON_OPTION" ]; then
    JPACKAGE_DEBUG_OPTS="$JPACKAGE_DEBUG_OPTS $ICON_OPTION"
fi

eval "$JAVA_HOME/bin/jpackage $JPACKAGE_DEBUG_OPTS"

echo "  Done."
echo ""

# ===========================================
# Step 7: Create distribution archives
# ===========================================
echo "[7/7] Creating distribution archives..."

cd "$RELEASE_DIR/linux"
tar -czvf "../$APP_NAME-$APP_VERSION-linux.tar.gz" "$APP_NAME" > /dev/null
cd - > /dev/null

cd "$RELEASE_DIR/linux-debug"
tar -czvf "../$APP_NAME-$APP_VERSION-linux-debug.tar.gz" "${APP_NAME}-Debug" > /dev/null
cd - > /dev/null

cd "$RELEASE_DIR/cross-platform"
zip -r "../$APP_NAME-$APP_VERSION-cross-platform.zip" . > /dev/null
cd - > /dev/null

echo "  Done."
echo ""

# ===========================================
# Cleanup
# ===========================================
echo "Cleaning temporary files..."
rm -rf "$TEMP_DIR"
echo "  Done."
echo ""

# ===========================================
# Summary
# ===========================================
echo "============================================"
echo " BUILD SUCCESSFUL!"
echo "============================================"
echo ""
echo " Output: $RELEASE_DIR/"
echo ""
echo " LINUX [Java bundled]:"
echo "   - $RELEASE_DIR/linux/$APP_NAME/bin/$APP_NAME"
echo "   - $RELEASE_DIR/linux-debug/${APP_NAME}-Debug/bin/${APP_NAME}-Debug"
echo ""
echo " CROSS-PLATFORM [requires Java 17+]:"
echo "   - $RELEASE_DIR/cross-platform/$APP_NAME.jar"
echo ""
echo " DISTRIBUTION ARCHIVES:"

LINUX_SIZE=$(du -h "$RELEASE_DIR/$APP_NAME-$APP_VERSION-linux.tar.gz" | cut -f1)
echo "   - $APP_NAME-$APP_VERSION-linux.tar.gz [$LINUX_SIZE]"

DEBUG_SIZE=$(du -h "$RELEASE_DIR/$APP_NAME-$APP_VERSION-linux-debug.tar.gz" | cut -f1)
echo "   - $APP_NAME-$APP_VERSION-linux-debug.tar.gz [$DEBUG_SIZE]"

CROSS_SIZE=$(du -h "$RELEASE_DIR/$APP_NAME-$APP_VERSION-cross-platform.zip" | cut -f1)
echo "   - $APP_NAME-$APP_VERSION-cross-platform.zip [$CROSS_SIZE]"

echo ""
echo "============================================"