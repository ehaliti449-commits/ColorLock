#!/data/data/com.termux/files/usr/bin/bash
# Update Flowix: takes the newest zip in Downloads, builds it on GitHub, installs it.
set -e
cd ~
zip=$(ls -t /sdcard/Download/Flowix*.zip | head -n1)
echo "Using $zip"
unzip -oq "$zip"
cd ColorLock
git add -A
git diff --cached --quiet || git commit -qm "$(basename "$zip" .zip)"
git push -q
sleep 8
id=$(gh run list -L1 --commit "$(git rev-parse HEAD)" --json databaseId -q '.[0].databaseId')
gh run watch "$id" --exit-status >/dev/null || { gh run view "$id" --log-failed | grep -A4 -E "error:|What went wrong" > /sdcard/Download/error.txt; echo "Build failed. Send error.txt from Downloads."; exit 1; }
rm -rf ~/flowix-apk
gh run download "$id" -n ColorLock -D ~/flowix-apk
su -c "cp $HOME/flowix-apk/app-debug.apk /data/local/tmp/flowix.apk && pm install -r /data/local/tmp/flowix.apk && killall com.android.systemui"
echo "Flowix updated."
