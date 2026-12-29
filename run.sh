#!/usr/bin/env bash
# Usage: bash run.sh treasure-grid
cd "$(dirname "$0")"
dir=$(ls -d [0-9]-"${1:-}" 2>/dev/null)
if [ -z "$dir" ]; then echo "Lessons: treasure-grid, station-scan, harvest-grid"; exit 1; fi
cd "$dir" && javac -d out Runner.java && java -cp out Runner
