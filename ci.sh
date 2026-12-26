chmod +x gradlew
./gradlew assembleDebug > build.log 2>&1 && exit 0
grep -nE -A20 "What went wrong|^e: |error:|FAILED" build.log | head -n 80
exit 1
