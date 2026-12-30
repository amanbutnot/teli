#!/usr/bin/env bash
set -euo pipefail
ADB="${ADB:-$HOME/Library/Android/sdk/platform-tools/adb}"
SERIAL="${DOCKPANEL_ADB_SERIAL:-S8GYPJ6599999999}"
DURATION_MIN="${1:-30}"
OUT="checkpoints/session-03/endurance/endurance-$(date +%Y%m%d-%H%M%S).csv"
mkdir -p "$(dirname "$OUT")"

echo "timestamp,minute,core_rss_kb,core_cpu_pct,android_total_pss_kb,android_java_kb,android_gl_kb,bat_temp_tenth_c,connected,rtt_avg_ms,dropped" > "$OUT"
echo "Running ${DURATION_MIN}-minute endurance test -> $OUT"

for m in $(seq 0 "$DURATION_MIN"); do
  TS="$(date -Iseconds)"
  CORE_LINE="$(ps -axo rss,%cpu,comm | awk '/dockpanel-core/ {print $1","$2; exit}')"
  CORE_RSS="${CORE_LINE%,*}"
  CORE_CPU="${CORE_LINE#*,}"
  MEM="$("$ADB" -s "$SERIAL" shell dumpsys meminfo com.dockpanel.android | tr -d '\r')"
  TOT_PSS="$(echo "$MEM" | awk '/TOTAL:/ {print $2; exit}')"
  JAVA_KB="$(echo "$MEM" | awk '/Java Heap:/ {print $3; exit}')"
  GL_KB="$(echo "$MEM" | awk '/GL mtrack/ {print $3; exit}')"
  TEMP="$("$ADB" -s "$SERIAL" shell dumpsys battery | tr -d '\r' | awk '/temperature:/ {print $2; exit}')"
  STATUS_JSON="$(curl -sS --max-time 3 http://127.0.0.1:8766/api/status || echo '{}')"
  PARSED="$(echo "$STATUS_JSON" | python3 -c "import sys,json; d=json.load(sys.stdin); print(f\"{d.get('connected',False)},{d.get('rtt',{}).get('avgMs',0):.2f},{d.get('droppedTelemetry',0)}\")" 2>/dev/null || echo "False,0,0")"
  echo "${TS},${m},${CORE_RSS:-0},${CORE_CPU:-0},${TOT_PSS:-0},${JAVA_KB:-0},${GL_KB:-0},${TEMP:-0},${PARSED}" | tee -a "$OUT"
  if [ "$m" -lt "$DURATION_MIN" ]; then
    sleep 60
  fi
done
echo "Endurance test finished: $OUT"
