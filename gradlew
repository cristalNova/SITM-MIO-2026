#!/bin/bash
# Gradle Wrapper Script for Unix/Linux/macOS
# Usage: ./gradlew :module:build

APP_NAME="Gradle"
APP_BASE_NAME=$(basename "$0")
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"

# Add default JVM options
DEFAULT_JVM_OPTS=""

# Use the maximum available, or set a fixed amount
if ! expr "$JAVA_HOME" : '/.*' > /dev/null; then
    JAVA_HOME=$(java -XshowSettings:properties -version 2>&1 | grep 'java.home' | awk '{print $NF}')
fi

if [ ! -x "$JAVA_HOME/bin/java" ] && ! command -v java &> /dev/null; then
    echo "Error: JAVA_HOME is not properly set."
    exit 1
fi

# Determine the Java command
if [ -x "$JAVA_HOME/bin/java" ]; then
    JAVACMD="$JAVA_HOME/bin/java"
else
    JAVACMD=java
fi

# Execute Gradle
exec "$JAVACMD" $DEFAULT_JVM_OPTS -classpath "$SCRIPT_DIR/gradle/wrapper/gradle-wrapper.jar" \
    org.gradle.wrapper.GradleWrapperMain "$@"
