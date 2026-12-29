#!/usr/bin/env bash
# Usage: bash run.sh case-files
cd "$(dirname "$0")"
dir=$(ls -d [0-9]-"${1:-}" 2>/dev/null)
if [ -z "$dir" ]; then echo "Lessons: case-files, station-scan, harvest-grid"; exit 1; fi
cd "$dir" && javac -d out Runner.java && java -cp out Runner
