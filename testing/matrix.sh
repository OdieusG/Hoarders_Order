#!/bin/bash
# usage: matrix.sh <loader> <versions...>
# Runs servertest.py for one loader across versions and appends a line per version to build/test-summary.txt.
cd "$(dirname "$0")/.." || exit 1
loader=$1; shift
for v in "$@"; do
  case $v in 1.21.1|1.21.4|1.21.5|1.21.8|1.21.10|1.21.11) bv=$v;; 26.1.2) bv=26.1;; *) bv=;; esac
  if [ "$loader" = paper ]; then task=":paper:runPaper${v//./}"; else task=":$v-$loader:runServer"; fi
  mkdir -p build; out=build/test-out-$loader-$v.txt
  BOTVER=$bv timeout 1500 python3 testing/servertest.py $task run/$loader/$v build/test-$loader-$v.log > $out 2>&1
  echo "$loader $v: $(grep -E 'RESULT|SERVER DID NOT START' $out | tail -1) $(grep -c '^FAIL' $out) fails" >> build/test-summary.txt
done
