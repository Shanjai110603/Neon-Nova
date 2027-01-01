@echo off
setlocal
set "JAVA_HOME=C:\Program Files\Android\openjdk\jdk-21.0.8"
set "ANDROID_HOME=C:\Users\shanj\AppData\Local\Android\Sdk"
set "GRADLE_USER_HOME=%~dp0.gradle"
call "C:\Users\shanj\.gradle\wrapper\dists\gradle-8.14-all\c2qonpi39x1mddn7hk5gh9iqj\gradle-8.14\bin\gradle.bat" -g "%GRADLE_USER_HOME%" --offline %*
endlocal
