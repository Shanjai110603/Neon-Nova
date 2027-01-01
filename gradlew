#!/bin/sh
export JAVA_HOME="/c/Program Files/Android/openjdk/jdk-21.0.8"
export ANDROID_HOME="/c/Users/shanj/AppData/Local/Android/Sdk"
DIR="$(cd "$(dirname "$0")" && pwd)"
exec /c/Users/shanj/.gradle/wrapper/dists/gradle-8.14-all/c2qonpi39x1mddn7hk5gh9iqj/gradle-8.14/bin/gradle -g "$DIR/.gradle" --offline "$@"
