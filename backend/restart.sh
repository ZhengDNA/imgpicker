#!/bin/bash
set -e

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$SCRIPT_DIR"

# ---- Configuration ----
# Set JAVA_HOME or use JAVA_BIN directly. If unset, use system java.
JAVA_BIN="/root/sdk/java/jdk-17.0.12/bin/java"
# Find the JAR in current directory (first match)
JAR_FILE="${JAR_FILE:-$(ls -1 imgpicker-backend-*.jar 2>/dev/null | head -1)}"
PID_FILE="app.pid"
LOG_DIR="logs"

# ---- Validate ----------------
if [ -z "$JAR_FILE" ] || [ ! -f "$JAR_FILE" ]; then
    echo "[ERROR] No JAR file found in current directory."
    echo "       Place imgpicker-backend-*.jar here or set JAR_FILE env."
    exit 1
fi

if ! command -v "$JAVA_BIN" &>/dev/null; then
    echo "[ERROR] Java not found: $JAVA_BIN"
    echo "       Set JAVA_BIN=/path/to/java or JAVA_HOME."
    exit 1
fi

echo "========================================="
echo "  ImagePicker Restart"
echo "  $(date '+%Y-%m-%d %H:%M:%S')"
echo "  Java: $JAVA_BIN"
echo "  JAR:  $JAR_FILE"
echo "========================================="

# ---- Stop existing process ----
if [ -f "$PID_FILE" ]; then
    PID=$(cat "$PID_FILE")
    echo "[STOP] Found PID: $PID"
    if kill -0 "$PID" 2>/dev/null; then
        echo "[STOP] Sending SIGTERM..."
        kill "$PID" 2>/dev/null
        for i in $(seq 1 10); do
            if ! kill -0 "$PID" 2>/dev/null; then
                echo "[STOP] Process stopped gracefully."
                break
            fi
            sleep 1
        done
        if kill -0 "$PID" 2>/dev/null; then
            echo "[STOP] Force killing..."
            kill -9 "$PID" 2>/dev/null
            sleep 1
        fi
    else
        echo "[STOP] Process not running (stale PID file)."
    fi
    rm -f "$PID_FILE"
else
    echo "[STOP] No PID file found."
fi

# ---- Start ----
echo "[START] Launching..."
mkdir -p "$LOG_DIR"

nohup "$JAVA_BIN" -jar "$JAR_FILE" \
    > "$LOG_DIR/stdout.log" \
    2> "$LOG_DIR/stderr.log" &

NEW_PID=$!
echo "[START] Process launched with PID: $NEW_PID"

sleep 2
if [ -f "$PID_FILE" ]; then
    ACTUAL_PID=$(cat "$PID_FILE")
    echo "[START] PID file written: $ACTUAL_PID"
    echo "[START] Application is running."
else
    echo "[START] PID file not yet written."
fi

echo ""
echo "Logs: tail -f $LOG_DIR/imgpicker.log"
echo "========================================="

