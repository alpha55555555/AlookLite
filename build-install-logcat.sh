set -x
cd /Users/yangsheng/Desktop/geminicli_workspace/AlookLite && JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-23.jdk/Contents/Home ./gradlew assembleDebug --info && adb install app/build/outputs/apk/debug/app-debug.apk && adb logcat -c && adb logcat | grep -iE "AlookLite|FATAL|AndroidRuntime|Exception|Error"
